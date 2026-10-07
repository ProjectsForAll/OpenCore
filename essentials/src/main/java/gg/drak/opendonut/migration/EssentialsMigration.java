package gg.drak.opendonut.migration;

import gg.drak.opendonut.orders.OrderStatus;
import gg.drak.opendonut.progression.ProgressionStat;
import gg.drak.opendonut.progression.Skill;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.config.YamlFile;
import gg.drak.opendonut.database.Database;
import gg.drak.opendonut.database.Database.Write;
import gg.drak.opendonut.selection.Cuboid;
import gg.drak.opendonut.settings.Setting;
import gg.drak.opendonut.util.Durations;
import gg.drak.opendonut.util.ItemCodec;
import gg.drak.opendonut.util.StoredLocation;
import gg.drak.opendonut.util.Text;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.function.Predicate;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;

/**
 * The 2.x data import with the essentials edition's systems added: karma, collections,
 * progression, pacifism, community goals, bounties, buy orders and server toggles. Their
 * steps run after every shared step.
 */
public final class EssentialsMigration extends LegacyMigration {
    @Override
    List<Step> steps() {
        List<Step> steps = super.steps();
        steps.addAll(List.of(
                new Step("v2:karma", this::karma),
                new Step("v2:collections", this::collections),
                new Step("v2:progression", this::progression),
                new Step("v2:pacifism", this::pacifism),
                new Step("v2:community-goals", this::communityGoals),
                new Step("v2:bounties", this::bounties),
                new Step("v2:orders", this::orders),
                new Step("v2:server-toggles", this::serverToggles)));
        return steps;
    }

    @Override
    List<String> unmappedTables() {
        return UNMAPPED;
    }

    @Override
    List<String> unmappedFiles() {
        return UNMAPPED_FILES;
    }

    // ---- karma, collections, progression, pacifism -----------------------------------------

    /**
     * The {@code season_id} filter for a seasonal 2.x table: the season set in the 2.x config
     * when that season has rows, else the newest one. Other seasons are left behind.
     */
    private String season(String table) throws Exception {
        if (!source.hasColumn(table, "season_id")) {
            return "";
        }
        Set<Long> present = new HashSet<>();
        source.each("SELECT DISTINCT season_id FROM " + table, row -> present.add(row.getLong(1)));
        long configured = source.getConfig().getLong("database.season", -1);
        long season = present.contains(configured) ? configured : present.stream().max(Long::compare).orElse(1L);
        if (present.size() > 1) {
            note(table + ": imported season " + season + " of " + present);
        }
        return " WHERE season_id = " + season;
    }

    /** The first of {@code candidates} that {@code table} has as a column, or null. */
    private String column(String table, String... candidates) {
        for (String candidate : candidates) {
            if (source.hasColumn(table, candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static String orNull(String column) {
        return column == null ? "NULL" : column;
    }

    /** Karma adds onto any v3 karma; the auto wb/gg choices are kept only for players new to v3. */
    private String karma(String id) throws Exception {
        if (!source.hasTable("donut_karma")) {
            commit(id, List.of());
            return "no donut_karma table";
        }
        String table = db.table("karma");
        Set<String> existing = new HashSet<>(db.query("SELECT uuid FROM " + table, row -> row.getString(1)));
        String wb = source.hasColumn("donut_karma", "auto_wb") ? "auto_wb" : "1";
        String gg = source.hasColumn("donut_karma", "auto_gg") ? "auto_gg" : "1";
        List<Write> writes = new ArrayList<>();
        source.each("SELECT uuid, karma, " + wb + ", " + gg + " FROM donut_karma", row -> {
            UUID uuid = uuid(row.getString(1));
            if (uuid == null) {
                return;
            }
            long karma = Math.max(0, row.getLong(2));
            if (existing.contains(uuid.toString())) {
                writes.add(new Write("UPDATE " + table + " SET karma = karma + ? WHERE uuid = ?", karma, uuid));
            } else {
                writes.add(new Write("INSERT INTO " + table + " (uuid, name, karma, auto_wb, auto_gg) VALUES (?, ?, ?, ?, ?)",
                        uuid, truncate(names.get(uuid), 16), karma, row.getLong(3) != 0 ? 1 : 0, row.getLong(4) != 0 ? 1 : 0));
            }
        });
        commit(id, writes);
        return writes.size() + " players' karma";
    }

    /**
     * Collection amounts add onto v3's; claimed levels stay claimed. A 2.x server with
     * {@code collections.use-vanilla-stats} kept no amounts of its own, only vanilla
     * statistics, which {@code collections-sync-stats} reads.
     */
    private String collections(String id) throws Exception {
        if (source.getConfig().getBoolean("collections.use-vanilla-stats", false)) {
            note("2.x read collections from vanilla statistics; v3 does the same while the "
                    + "collections-sync-stats server setting is on (/collectionsadmin sync all to run it now)");
        }
        List<Write> writes = new ArrayList<>();
        int amounts = 0;
        if (source.hasTable("donut_collections")) {
            String table = db.table("collections");
            Set<String> existing = new HashSet<>(db.query("SELECT uuid, collection_id FROM " + table,
                    row -> row.getString(1) + "|" + row.getString(2)));
            String name = orNull(column("donut_collections", "player_name"));
            source.each("SELECT uuid, collection_id, amount, " + name + " FROM donut_collections" + season("donut_collections"), row -> {
                UUID uuid = uuid(row.getString(1));
                String collection = row.getString(2);
                if (uuid == null || collection == null || row.getLong(3) <= 0) {
                    return;
                }
                if (existing.contains(uuid + "|" + collection)) {
                    writes.add(new Write("UPDATE " + table + " SET amount = amount + ? WHERE uuid = ? AND collection_id = ?",
                            row.getLong(3), uuid, collection));
                } else {
                    String playerName = row.getString(4) != null ? row.getString(4) : names.get(uuid);
                    writes.add(new Write("INSERT INTO " + table + " (uuid, collection_id, name, amount) VALUES (?, ?, ?, ?)",
                            uuid, collection, truncate(playerName, 16), row.getLong(3)));
                }
            });
            amounts = writes.size();
        }
        String claims = "donut_collection_tier_claims";
        if (source.hasTable(claims)) {
            String sql = insertIgnore("collection_claims", "uuid", "collection_id", "tier", "claimed_at", "karma");
            String karma = source.hasColumn(claims, "karma_awarded") ? "karma_awarded" : "0";
            String claimed = source.hasColumn(claims, "claimed_at") ? "claimed_at" : "0";
            source.each("SELECT uuid, collection_id, tier, " + claimed + ", " + karma + " FROM " + claims + season(claims), row -> {
                if (uuid(row.getString(1)) != null && row.getString(2) != null) {
                    writes.add(new Write(sql, row.getString(1), row.getString(2), row.getInt(3), millis(row.getLong(4)), row.getLong(5)));
                }
            });
        }
        commit(id, writes);
        return amounts + " collection amounts, " + (writes.size() - amounts) + " claimed levels";
    }

    /**
     * The categories OpenDonut counts itself (chat, joins, leaves, crafts, pickups) and skill
     * XP add onto v3's. Categories v3 reads from vanilla statistics already hold lifetime
     * totals, and block counts arrive with the stats step, so those 2.x values are skipped.
     */
    private String progression(String id) throws Exception {
        if (source.getConfig().getBoolean("progression.use-vanilla-stats", false)) {
            note("2.x read progression from vanilla statistics; v3 does the same while the "
                    + "progression-sync-stats server setting is on (/progressionadmin sync all to run it now)");
        }
        Map<UUID, Map<String, Double>> totals = new LinkedHashMap<>();
        Set<String> skipped = new TreeSet<>();
        if (source.hasTable("donut_progression_stats")) {
            source.each("SELECT uuid, type, value FROM donut_progression_stats" + season("donut_progression_stats"), row -> {
                UUID uuid = uuid(row.getString(1));
                ProgressionStat stat = ProgressionStat.byKey(row.getString(2));
                if (uuid == null || stat == null || row.getDouble(3) <= 0) {
                    return;
                }
                if (!stat.counted()) {
                    skipped.add(stat.key());
                    return;
                }
                totals.computeIfAbsent(uuid, k -> new LinkedHashMap<>()).merge(stat.key(), row.getDouble(3), Double::sum);
            });
        }
        if (source.hasTable("donut_progression_skills")) {
            source.each("SELECT uuid, skill, xp FROM donut_progression_skills" + season("donut_progression_skills"), row -> {
                UUID uuid = uuid(row.getString(1));
                Skill skill = skill(row.getString(2));
                if (uuid == null || row.getDouble(3) <= 0) {
                    return;
                }
                if (skill == null) {
                    skipped.add("skill " + row.getString(2));
                    return;
                }
                totals.computeIfAbsent(uuid, k -> new LinkedHashMap<>()).merge(skill.column(), row.getDouble(3), Double::sum);
            });
        }
        if (!skipped.isEmpty()) {
            note("not imported (v3 reads these from vanilla statistics or /stats, or has no such skill): " + skipped);
        }
        String table = db.table("progression");
        Set<String> existing = new HashSet<>(db.query("SELECT uuid FROM " + table, row -> row.getString(1)));
        List<Write> writes = new ArrayList<>();
        for (Map.Entry<UUID, Map<String, Double>> entry : totals.entrySet()) {
            List<String> columns = new ArrayList<>(entry.getValue().keySet());
            List<Object> params = new ArrayList<>(entry.getValue().values());
            if (existing.contains(entry.getKey().toString())) {
                params.add(entry.getKey());
                writes.add(new Write("UPDATE " + table + " SET "
                        + String.join(", ", columns.stream().map(c -> c + " = " + c + " + ?").toList())
                        + " WHERE uuid = ?", params.toArray()));
            } else {
                params.add(0, truncate(names.get(entry.getKey()), 16));
                params.add(0, entry.getKey());
                writes.add(new Write("INSERT INTO " + table + " (uuid, name, " + String.join(", ", columns) + ") VALUES ("
                        + String.join(", ", Collections.nCopies(columns.size() + 2, "?")) + ")", params.toArray()));
            }
        }
        commit(id, writes);
        return writes.size() + " players' progression counters and skills";
    }

    private static Skill skill(String key) {
        if (key == null) {
            return null;
        }
        try {
            return Skill.valueOf(key.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private String pacifism(String id) throws Exception {
        if (!source.hasTable("donut_pacifism")) {
            commit(id, List.of());
            return "no donut_pacifism table";
        }
        String sql = insertIgnore("pacifism", "uuid", "pvp_enabled", "last_toggle");
        String toggled = source.hasColumn("donut_pacifism", "last_toggle_millis") ? "last_toggle_millis" : "0";
        List<Write> writes = new ArrayList<>();
        source.each("SELECT uuid, pvp_enabled, " + toggled + " FROM donut_pacifism", row -> {
            if (uuid(row.getString(1)) != null) {
                writes.add(new Write(sql, row.getString(1), row.getLong(2) != 0 ? 1 : 0, millis(row.getLong(3))));
            }
        });
        commit(id, writes);
        return writes.size() + " PVP choices";
    }

    // ---- community goals, bounties, orders, server toggles ---------------------------------

    /** Goals with their point rules, scores and place/break balances; a goal id v3 already has is left alone. */
    private String communityGoals(String id) throws Exception {
        if (!source.hasTable("donut_community_goals")) {
            commit(id, List.of());
            return "no donut_community_goals table";
        }
        Set<String> existing = new HashSet<>(db.query("SELECT goal_id FROM " + db.table("community_goals"), row -> row.getString(1)));
        Set<String> imported = new HashSet<>();
        List<Write> writes = new ArrayList<>();
        String goals = insertIgnore("community_goals", "goal_id", "goal_type", "status", "created_at", "started_at",
                "ended_at", "timed_end_at");
        String timed = source.hasColumn("donut_community_goals", "timed_end_at") ? "timed_end_at" : "0";
        source.each("SELECT id, goal_type, status, created_at, started_at, ended_at, " + timed + " FROM donut_community_goals", row -> {
            String goal = row.getString(1);
            if (goal == null || goal.length() > 32 || existing.contains(goal)) {
                note("community goal '" + goal + "' skipped: "
                        + (goal != null && existing.contains(goal) ? "it already exists in v3" : "id longer than 32 characters"));
                return;
            }
            imported.add(goal);
            writes.add(new Write(goals, goal, row.getString(2), row.getString(3), millis(row.getLong(4)), millis(row.getLong(5)),
                    millis(row.getLong(6)), millis(row.getLong(7))));
        });
        if (source.hasTable("donut_community_goal_rules")) {
            String sql = insertIgnore("community_goal_rules", "goal_id", "target_key", "points");
            source.each("SELECT goal_id, target_key, points FROM donut_community_goal_rules", row -> {
                if (imported.contains(row.getString(1))) {
                    writes.add(new Write(sql, row.getString(1), row.getString(2), row.getLong(3)));
                }
            });
        }
        if (source.hasTable("donut_community_goal_scores")) {
            String sql = insertIgnore("community_goal_scores", "goal_id", "uuid", "name", "points");
            String name = orNull(column("donut_community_goal_scores", "player_name"));
            source.each("SELECT goal_id, uuid, " + name + ", points FROM donut_community_goal_scores", row -> {
                UUID uuid = uuid(row.getString(2));
                if (imported.contains(row.getString(1)) && uuid != null) {
                    String playerName = row.getString(3) != null ? row.getString(3) : names.getOrDefault(uuid, "Unknown");
                    writes.add(new Write(sql, row.getString(1), uuid, truncate(playerName, 16), row.getLong(4)));
                }
            });
        }
        if (source.hasTable("donut_community_goal_mining_balances")) {
            String sql = insertIgnore("community_goal_balances", "goal_id", "uuid", "target_key", "balance");
            source.each("SELECT goal_id, uuid, target_key, balance FROM donut_community_goal_mining_balances", row -> {
                if (imported.contains(row.getString(1)) && uuid(row.getString(2)) != null) {
                    writes.add(new Write(sql, row.getString(1), row.getString(2), row.getString(3), row.getLong(4)));
                }
            });
        }
        commit(id, writes);
        return imported.size() + " community goals (" + writes.size() + " rows with rules, scores and balances)";
    }

    /**
     * Bounty pots add onto v3's. 2.x created this table inside its obfuscated code, so the
     * columns are found by name; a table whose columns are not recognised is reported and
     * left as it is.
     */
    private String bounties(String id) throws Exception {
        if (!source.hasTable("bounties")) {
            commit(id, List.of());
            return "no bounties table";
        }
        String target = column("bounties", "uuid", "target_uuid", "player_uuid");
        String amount = column("bounties", "amount", "bounty", "total", "value", "reward");
        if (target == null || amount == null) {
            note("bounties columns " + source.columns("bounties") + " were not recognised; nothing imported. "
                    + "Delete the v2:bounties row from the migrations table to retry after a fix.");
            commit(id, List.of());
            return "0 bounties (unrecognised table)";
        }
        String name = orNull(column("bounties", "player_name", "target_name", "name"));
        String table = db.table("bounties");
        Set<String> existing = new HashSet<>(db.query("SELECT target_uuid FROM " + table, row -> row.getString(1)));
        Map<UUID, Double> pots = new LinkedHashMap<>();
        Map<UUID, String> potNames = new HashMap<>();
        source.each("SELECT " + target + ", " + amount + ", " + name + " FROM bounties", row -> {
            UUID uuid = uuid(row.getString(1));
            if (uuid != null && row.getDouble(2) > 0) {
                pots.merge(uuid, row.getDouble(2), Double::sum);
                if (row.getString(3) != null) {
                    potNames.put(uuid, row.getString(3));
                }
            }
        });
        long now = System.currentTimeMillis();
        List<Write> writes = new ArrayList<>();
        pots.forEach((uuid, pot) -> {
            if (existing.contains(uuid.toString())) {
                writes.add(new Write("UPDATE " + table + " SET amount = amount + ?, updated_at = ? WHERE target_uuid = ?", pot, now, uuid));
            } else {
                writes.add(new Write("INSERT INTO " + table + " (target_uuid, target_name, amount, updated_at) VALUES (?, ?, ?, ?)",
                        uuid, truncate(potNames.getOrDefault(uuid, names.get(uuid)), 16), pot, now));
            }
        });
        commit(id, writes);
        return writes.size() + " bounties";
    }

    /**
     * Open 2.x buy orders become v3 orders holding the same escrow: whatever is still
     * undelivered times the price each. v3 then refunds, expires and hands out delivered
     * items as usual. Like bounties, the 2.x columns are found by name.
     */
    private String orders(String id) throws Exception {
        String legacy = "donut_orders";
        if (!source.hasTable(legacy)) {
            commit(id, List.of());
            return "no donut_orders table";
        }
        String owner = column(legacy, "owner_uuid", "uuid", "owner", "player_uuid");
        String material = column(legacy, "material", "item_type", "item");
        String total = column(legacy, "total_amount", "amount", "quantity");
        String price = column(legacy, "price_per_item", "price_each", "price");
        if (owner == null || material == null || total == null || price == null) {
            note("donut_orders columns " + source.columns(legacy) + " were not recognised; nothing imported. "
                    + "Delete the v2:orders row from the migrations table to retry after a fix.");
            commit(id, List.of());
            return "0 orders (unrecognised table)";
        }
        String select = String.join(", ", owner, material, total, price,
                orNull(column(legacy, "owner_name", "player_name", "name")),
                orNull(column(legacy, "delivered_amount", "delivered")),
                orNull(column(legacy, "collected_amount", "collected")),
                orNull(column(legacy, "creation_time", "created_at", "created")),
                orNull(column(legacy, "expiry_time", "expires_at", "expiry", "expiry_time_timestamp")),
                orNull(column(legacy, "enchantments", "enchants")));
        long now = System.currentTimeMillis();
        long lifetime = Math.max(60_000L, Durations.tryParseMillis(plugin.getConf().string("orders.expiration", "7d")));
        String table = db.table("orders");
        List<Write> writes = new ArrayList<>();
        double[] held = {0};
        source.each("SELECT " + select + " FROM " + legacy, row -> {
            UUID uuid = uuid(row.getString(1));
            Material type = row.getString(2) == null ? null : Material.matchMaterial(row.getString(2));
            int amount = row.getInt(3);
            double each = row.getDouble(4);
            if (uuid == null || type == null || type.isAir() || amount <= 0 || each <= 0) {
                note("order of " + row.getString(2) + " by " + row.getString(1) + " skipped: unreadable");
                return;
            }
            int delivered = Math.max(0, Math.min(amount, row.getInt(6)));
            int collected = Math.max(0, Math.min(delivered, row.getInt(7)));
            if (delivered >= amount && collected >= delivered) {
                return;
            }
            ItemStack item = new ItemStack(type);
            applyEnchantments(item, row.getString(10));
            double escrow = Math.round((amount - delivered) * each * 100) / 100.0;
            held[0] += escrow;
            long createdAt = row.getLong(8) > 0 ? millis(row.getLong(8)) : now;
            long expiresAt = row.getLong(9) > 0 ? millis(row.getLong(9)) : createdAt + lifetime;
            String playerName = row.getString(5) != null ? row.getString(5) : names.getOrDefault(uuid, "Unknown");
            writes.add(new Write("INSERT INTO " + table + " (owner, owner_name, item, amount, price_each, delivered, collected, "
                    + "escrow, status, created_at, expires_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    uuid, truncate(playerName, 16), ItemCodec.encodeOne(item), amount, each, delivered, collected, escrow,
                    (delivered >= amount ? OrderStatus.COMPLETED : OrderStatus.ACTIVE).name(), createdAt, expiresAt));
        });
        commit(id, writes);
        return writes.size() + " orders holding " + Math.round(held[0] * 100) / 100.0 + " in escrow";
    }

    /** 2.x stored an order's enchantments as JSON of enchantment key to level. */
    private void applyEnchantments(ItemStack item, String json) {
        if (json == null || json.isBlank() || json.equals("{}")) {
            return;
        }
        try {
            JsonObject object = JsonParser.parseString(json).getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                String key = entry.getKey().toLowerCase(Locale.ROOT);
                NamespacedKey namespaced = key.contains(":") ? NamespacedKey.fromString(key) : NamespacedKey.minecraft(key);
                Enchantment enchantment = namespaced == null ? null : RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT).get(namespaced);
                if (enchantment == null) {
                    note("order enchantment '" + entry.getKey() + "' is unknown; left off");
                    continue;
                }
                int level = entry.getValue().getAsInt();
                item.editMeta(meta -> {
                    if (meta instanceof EnchantmentStorageMeta book) {
                        book.addStoredEnchant(enchantment, level, true);
                    } else {
                        meta.addEnchant(enchantment, level, true);
                    }
                });
            }
        } catch (RuntimeException exception) {
            note("order enchantments '" + json + "' unreadable; left off: " + exception.getMessage());
        }
    }

    /** An active wither or explosion toggle from its 2.x YAML file, unless v3 has that toggle set already. */
    private String serverToggles(String id) throws Exception {
        String sql = insertIgnore("server_toggles", "toggle_id", "enabled", "expires_at");
        long now = System.currentTimeMillis();
        List<Write> writes = new ArrayList<>();
        for (String[] toggle : new String[][]{{"withertoggle.yml", "wither toggle"}, {"explosiontoggle.yml", "explosion toggle"}}) {
            File file = source.file(toggle[0]);
            if (!file.isFile()) {
                continue;
            }
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            long expires = yaml.getLong("expires-at-millis", 0);
            if (yaml.getBoolean("enabled", false) && (expires <= 0 || expires > now)) {
                writes.add(new Write(sql, toggle[1], 1, Math.max(0, expires)));
            }
        }
        commit(id, writes);
        return writes.size() + " active server toggles";
    }
}
