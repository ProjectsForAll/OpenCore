package gg.drak.opendonut.migration;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.config.YamlFile;
import gg.drak.opendonut.database.Database;
import gg.drak.opendonut.database.Database.Write;
import gg.drak.opendonut.orders.OrderStatus;
import gg.drak.opendonut.progression.ProgressionStat;
import gg.drak.opendonut.progression.Skill;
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
 * Imports the data of an OpenDonut 2.x install into the v3 schema, once.
 *
 * <p>Runs at startup after every module has created its tables and before online players
 * are loaded. Each import step records a marker in {@code od_migrations} when it finishes,
 * so a failed step is retried on the next start and a finished one never runs twice.
 * Nothing is marked while no 2.x data is found, so dropping a 2.x {@code database.db} into
 * the data folder later still imports it.
 *
 * <p>The 2.x data is only ever read. Before the first write, the 2.x database files and
 * data files are copied into {@code legacy-v2-backup-<time>/} and the v3 SQLite database is
 * snapshotted next to itself. Where v3 already holds data for the same key, the v3 data is
 * kept (currencies and counters are added together instead) and the conflict is listed in
 * {@code migration-v2-report.txt}, along with every 2.x table that has no v3 counterpart.
 */
public final class LegacyMigration {
    private static final int CHUNK = 250;
    /** Slots of the 2.x settings menu as shipped, for installs whose settings.yml is gone. */
    private static final Map<Integer, String> DEFAULT_SETTING_SLOTS = Map.ofEntries(
            Map.entry(0, "public_chat"), Map.entry(1, "private_messages"), Map.entry(2, "server_messages"),
            Map.entry(3, "hotbar_messages"), Map.entry(4, "pay_alerts"), Map.entry(5, "bounty_alerts"),
            Map.entry(6, "auction_alerts"), Map.entry(9, "fast_crystals"), Map.entry(10, "totem_particles"),
            Map.entry(11, "explosion_particles"), Map.entry(12, "explosion_sounds"), Map.entry(13, "quick_auction_buy"),
            Map.entry(14, "chainmail_on_respawn"), Map.entry(15, "disable_mob_spawns"), Map.entry(18, "player_visibility"),
            Map.entry(19, "scoreboard"), Map.entry(20, "tpa_confirm_menus"), Map.entry(21, "sound_notifications"),
            Map.entry(22, "order_notifications"), Map.entry(23, "random_coords"), Map.entry(27, "duel_requests"),
            Map.entry(28, "tpa_requests"), Map.entry(29, "tpa_here_requests"), Map.entry(30, "team_invites"),
            Map.entry(31, "payments"), Map.entry(32, "team_chat"), Map.entry(33, "worth_display"),
            Map.entry(34, "after_duel_songs"), Map.entry(35, "quiet_spawn"));
    /** 2.x tables whose data has no place in v3; they are listed in the report and left untouched. */
    private static final List<String> UNMAPPED = List.of(
            "donut_progression_players", "donut_leaderboard_stats",
            "auction_items", "auction_expired_items", "player_sell_earned", "player_shop_spent",
            "player_sell_history", "sell_multipliers", "crate_keys", "crate_locations", "advent_claims",
            "donut_billford_items", "first_join_tracker", "afk_zones", "duel_arenas", "donut_worldguard_regions",
            "shard_boosters", "team_permissions", "donut_claims", "donut_claim_roles", "donut_claim_role_flags",
            "donut_claim_members", "donut_claim_bank", "donut_land_levels", "donut_nations",
            "donut_nation_members", "donut_wars", "donut_rentals");
    private static final List<String> UNMAPPED_FILES = List.of(
            "transactions.dat", "runtime-data.yml",
            "billford-npc.yml", "guis/shop/state.yml");

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final Database db = plugin.getDatabase();
    private final List<String> report = new ArrayList<>();
    private final Map<UUID, String> names = new HashMap<>();
    private final Map<String, UUID> byName = new HashMap<>();
    private String markerTable;
    private LegacySource source;
    private boolean wrote;

    @FunctionalInterface
    private interface StepBody {
        /** Imports the step's data and returns a short summary such as "12 homes". */
        String run(String id) throws Exception;
    }

    private record Step(String id, StepBody body) {
    }

    private List<Step> steps() {
        return List.of(
                new Step("v2:economy", id -> currency(id, "donut_economy", "balance", "player_name", "balances",
                        plugin.getConf().decimal("economy.starting-balance", 0), false)),
                new Step("v2:shards", id -> currency(id, "player_shards", "shards", null, "shards",
                        plugin.getConf().integer("shards.starting-balance", 0), true)),
                new Step("v2:credits", id -> currency(id, "donut_credits", "balance", "player_name", "credits", 0, true)),
                new Step("v2:homes", this::homes),
                new Step("v2:bans", this::bans),
                new Step("v2:teams", this::teams),
                new Step("v2:enderchests", this::enderChests),
                new Step("v2:inventories", this::inventories),
                new Step("v2:back", this::backHistory),
                new Step("v2:locations", this::locations),
                new Step("v2:staff-state", this::staffState),
                new Step("v2:settings", this::settings),
                new Step("v2:tags", this::tags),
                new Step("v2:nicknames", this::nicknames),
                new Step("v2:streamers", this::streamers),
                new Step("v2:stats", this::stats),
                new Step("v2:reports", this::reports),
                new Step("v2:credit-shop", this::creditShop),
                new Step("v2:warps", this::warps),
                new Step("v2:spawns", this::spawns),
                new Step("v2:aliases", this::aliases),
                new Step("v2:inventory-backups", this::inventoryBackups),
                new Step("v2:karma", this::karma),
                new Step("v2:collections", this::collections),
                new Step("v2:progression", this::progression),
                new Step("v2:pacifism", this::pacifism),
                new Step("v2:community-goals", this::communityGoals),
                new Step("v2:bounties", this::bounties),
                new Step("v2:orders", this::orders),
                new Step("v2:server-toggles", this::serverToggles));
    }

    /**
     * Runs every import step not yet recorded as done. Blocks until finished; the work runs
     * on the database thread so it never competes with queued writes for the connection.
     *
     * @return whether any data was written, so modules should re-read what they cache
     */
    public boolean run() {
        if (!plugin.getConf().bool("legacy-migration.enabled", true)) {
            return false;
        }
        try {
            return db.supply(this::migrate).join();
        } catch (CompletionException exception) {
            plugin.logSevere("The OpenDonut 2.x data import failed; it will be retried on the next start.", exception.getCause());
            return false;
        }
    }

    private boolean migrate() throws Exception {
        markerTable = db.table("migrations");
        db.schema("CREATE TABLE IF NOT EXISTS " + markerTable + " (id VARCHAR(64) NOT NULL PRIMARY KEY, applied BIGINT NOT NULL)");
        Set<String> done = new HashSet<>(db.query("SELECT id FROM " + markerTable, row -> row.getString(1)));
        List<Step> pending = steps().stream().filter(step -> !done.contains(step.id())).toList();
        if (pending.isEmpty()) {
            return false;
        }
        if (!legacyDataPresent()) {
            return false;
        }
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date());
        backUpLegacyFiles(stamp);
        Optional<LegacySource> opened;
        try {
            opened = LegacySource.open();
        } catch (SQLException exception) {
            plugin.logSevere("Found OpenDonut 2.x data but could not open its database (" + exception.getMessage()
                    + "). Nothing was imported; this is retried on the next start.");
            return false;
        }
        if (opened.isEmpty()) {
            return false;
        }
        snapshotV3(stamp);
        try (LegacySource legacy = opened.get()) {
            source = legacy;
            plugin.logWarning("Importing OpenDonut 2.x data from " + legacy.getDescription() + "...");
            report.add("OpenDonut 2.x data import, " + new Date() + ", from " + legacy.getDescription());
            report.add("2.x config read from: " + legacy.getLegacyFolder());
            report.add("");
            loadNames();
            int failed = 0;
            for (Step step : pending) {
                long started = System.currentTimeMillis();
                try {
                    String summary = step.body().run(step.id());
                    if (!isMarked(step.id())) {
                        mark(step.id());
                    }
                    String line = step.id() + ": " + summary + " (" + (System.currentTimeMillis() - started) + " ms)";
                    report.add(line);
                    plugin.logInfo("2.x import " + line);
                } catch (Throwable throwable) {
                    failed++;
                    report.add(step.id() + ": FAILED, retried next start: " + throwable);
                    plugin.logSevere("2.x import step " + step.id() + " failed; it will be retried on the next start.", throwable);
                }
            }
            reportUnmapped();
            writeReport();
            plugin.logWarning("OpenDonut 2.x data import finished" + (failed > 0 ? " with " + failed + " failed step(s)" : "")
                    + ". Details: plugins/OpenDonut/migration-v2-report.txt");
        }
        return wrote;
    }

    // ---- bookkeeping ---------------------------------------------------------------------

    /** Whether anything a 2.x install writes is present, before touching the files. */
    private boolean legacyDataPresent() {
        File folder = plugin.getDataFolder();
        if (new File(folder, "database.db").isFile() || new File(folder, "bans.json").isFile()) {
            return true;
        }
        File[] moved = folder.listFiles(file -> file.isDirectory() && file.getName().startsWith("legacy-v2")
                && !file.getName().startsWith("legacy-v2-backup"));
        if (moved == null) {
            return false;
        }
        for (File dir : moved) {
            File config = new File(dir, "config.yml");
            if (config.isFile()) {
                String type = YamlConfiguration.loadConfiguration(config).getString("database.type", "sqlite");
                if (!type.equalsIgnoreCase("sqlite")) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Copies the 2.x database and data files aside, byte for byte, before anything is read. */
    private void backUpLegacyFiles(String stamp) {
        File folder = plugin.getDataFolder();
        File[] earlier = folder.listFiles(file -> file.isDirectory() && file.getName().startsWith("legacy-v2-backup-"));
        if (earlier != null && earlier.length > 0) {
            // A retry after a failed step; the files were copied before the first attempt.
            return;
        }
        File target = new File(folder, "legacy-v2-backup-" + stamp);
        int copied = 0;
        for (String name : List.of("database.db", "database.db-wal", "database.db-shm", "bans.json", "transactions.dat")) {
            File file = new File(folder, name);
            if (!file.isFile()) {
                continue;
            }
            try {
                Files.createDirectories(target.toPath());
                Files.copy(file.toPath(), target.toPath().resolve(name), StandardCopyOption.COPY_ATTRIBUTES);
                copied++;
            } catch (IOException exception) {
                plugin.logWarning("Could not back up " + file + " before the 2.x import: " + exception.getMessage());
            }
        }
        if (copied > 0) {
            plugin.logInfo("Backed up " + copied + " OpenDonut 2.x file(s) into " + target.getName() + "/.");
        }
    }

    private void snapshotV3(String stamp) {
        if (db.isMysql()) {
            return;
        }
        File target = new File(plugin.getDataFolder(), "storage/opendonut-before-v2-import-" + stamp + ".db");
        try {
            db.snapshotTo(target);
            plugin.logInfo("Saved a copy of the v3 database as storage/" + target.getName() + " before importing.");
        } catch (RuntimeException exception) {
            plugin.logWarning("Could not snapshot the v3 database before the 2.x import: " + exception.getMessage());
        }
    }

    private boolean isMarked(String id) {
        return db.queryOne("SELECT id FROM " + markerTable + " WHERE id = ?", row -> row.getString(1), id).isPresent();
    }

    private void mark(String id) {
        db.update(markerWrite(id).sql(), markerWrite(id).params());
    }

    private Write markerWrite(String id) {
        return new Write(db.upsert(markerTable, new String[]{"id"}, new String[]{"applied"}), id, System.currentTimeMillis());
    }

    /**
     * Commits {@code writes} together with the step's marker, so the step applies exactly
     * once. If the database rejects a row, the whole batch rolls back and is applied row by
     * row instead, so one bad row is reported rather than blocking the step forever.
     */
    private void commit(String id, List<Write> writes) {
        List<Write> all = new ArrayList<>(writes);
        all.add(markerWrite(id));
        try {
            db.transaction(all);
        } catch (Database.DataException exception) {
            applyOneByOne(writes);
            mark(id);
        }
        if (!writes.isEmpty()) {
            wrote = true;
        }
    }

    /** Commits part of a large step on its own; the step dedupes rows so a retry is safe. */
    private void commitChunk(List<Write> writes) {
        if (writes.isEmpty()) {
            return;
        }
        try {
            db.transaction(new ArrayList<>(writes));
        } catch (Database.DataException exception) {
            applyOneByOne(writes);
        }
        writes.clear();
        wrote = true;
    }

    private void applyOneByOne(List<Write> writes) {
        for (Write write : writes) {
            try {
                db.update(write.sql(), write.params());
            } catch (Database.DataException exception) {
                note("row rejected by the database, skipped: " + java.util.Arrays.toString(write.params()) + " (" + exception.getMessage() + ")");
            }
        }
    }

    private String insertIgnore(String table, String... columns) {
        return db.upsert(db.table(table), columns, new String[0]);
    }

    private void note(String line) {
        report.add("    " + line);
    }

    private void reportUnmapped() throws SQLException {
        List<String> lines = new ArrayList<>();
        for (String table : UNMAPPED) {
            long rows = source.count(table);
            if (rows > 0) {
                lines.add(table + " (" + rows + " rows)");
            }
        }
        if (source.hasTable("player_stats") && source.count("player_stats") > 0) {
            lines.add("player_stats kills/deaths/mob kills/playtime (v3 reads these from vanilla statistics)");
        }
        if (source.hasTable("crossserver_inventory") && !source.getConfig().getBoolean("cross-server.inventory-sync", false)
                && source.count("crossserver_inventory") > 0) {
            lines.add("crossserver_inventory (" + source.count("crossserver_inventory")
                    + " rows; cross-server inventory sync was off, so vanilla player data is authoritative)");
        }
        for (String name : UNMAPPED_FILES) {
            File file = source.file(name);
            if (file.isFile()) {
                lines.add(file.getPath());
            }
        }
        if (lines.isEmpty()) {
            return;
        }
        report.add("");
        report.add("Not imported (no v3 counterpart); left untouched in the 2.x database or data folder:");
        lines.forEach(line -> report.add("    " + line));
    }

    private void writeReport() {
        File file = new File(plugin.getDataFolder(), "migration-v2-report.txt");
        List<String> out = new ArrayList<>(report);
        out.add("");
        try {
            Files.write(file.toPath(), out, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException exception) {
            plugin.logWarning("Could not write " + file + ": " + exception.getMessage());
            report.forEach(plugin::logInfo);
        }
    }

    // ---- shared helpers ------------------------------------------------------------------

    /** Player names from every 2.x table that pairs them with a UUID, for name lookups. */
    private void loadNames() throws Exception {
        String[][] sources = {
                {"first_join_tracker", "username"}, {"donut_economy", "player_name"}, {"donut_afk", "player_name"},
                {"donut_credits", "player_name"}, {"donut_karma", "player_name"}, {"donut_pacifism", "player_name"},
                {"donut_staff_inventory_cache", "player_name"}, {"donut_streamers", "player_name"},
                {"bounties", "player_name"}, {"donut_progression_players", "name"}};
        for (String[] pair : sources) {
            if (source.hasColumn(pair[0], pair[1]) && source.hasColumn(pair[0], "uuid")) {
                source.each("SELECT uuid, " + pair[1] + " FROM " + pair[0], row -> remember(uuid(row.getString(1)), row.getString(2)));
            }
        }
        db.query("SELECT uuid, name FROM " + db.table("player_stats") + " WHERE name IS NOT NULL",
                row -> {
                    remember(uuid(row.getString(1)), row.getString(2));
                    return null;
                });
    }

    private void remember(UUID uuid, String name) {
        if (uuid == null || name == null || name.isBlank()) {
            return;
        }
        names.putIfAbsent(uuid, name);
        byName.putIfAbsent(name.toLowerCase(Locale.ROOT), uuid);
    }

    /** A UUID for {@code name} without any web lookup: 2.x tables first, then the server's user cache. */
    private UUID resolve(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        UUID known = byName.get(name.toLowerCase(Locale.ROOT));
        if (known != null) {
            return known;
        }
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
        return cached == null ? null : cached.getUniqueId();
    }

    private static UUID uuid(String text) {
        if (text == null) {
            return null;
        }
        try {
            return UUID.fromString(text.trim());
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static String truncate(String text, int max) {
        return text == null || text.length() <= max ? text : text.substring(0, max);
    }

    /** A 2.x location spread over columns, as a v3 {@code world;x;y;z;yaw;pitch} string. */
    private static String location(ResultSet row, String prefix) throws SQLException {
        String world = row.getString(prefix + "world");
        if (world == null || world.isBlank() || row.getObject(prefix + "x") == null) {
            return null;
        }
        return new StoredLocation(world, row.getDouble(prefix + "x"), row.getDouble(prefix + "y"), row.getDouble(prefix + "z"),
                row.getFloat(prefix + "yaw"), row.getFloat(prefix + "pitch")).serialize();
    }

    /** 2.x wrote milliseconds, but tolerates seconds (anything below year 5138 in seconds). */
    private static long millis(long value) {
        return value > 0 && value < 100_000_000_000L ? value * 1000 : value;
    }

    /**
     * Which rows of a table with a {@code server_id} column belong to this server: the 2.x
     * {@code server-id}, falling back to every row when the table only ever held one server.
     */
    private Predicate<String> serverFilter(String table, String fallbackId) throws Exception {
        if (!source.hasColumn(table, "server_id")) {
            return id -> true;
        }
        Set<String> present = new HashSet<>();
        source.each("SELECT DISTINCT server_id FROM " + table, row -> present.add(row.getString(1)));
        present.remove(null);
        String configured = source.getConfig().getString("server-id", fallbackId);
        if (present.size() <= 1 || !present.contains(configured)) {
            if (present.size() > 1) {
                note("rows from several servers " + present + " and none from server-id '" + configured + "'; imported all of them");
            }
            return id -> true;
        }
        if (present.size() > 1) {
            note("imported only server-id '" + configured + "'; rows of " + present + " from other servers were skipped");
        }
        return id -> id == null || id.equals(configured);
    }

    // ---- currencies ------------------------------------------------------------------------

    /**
     * A 2.x balance table into a v3 one. A player who already has a v3 balance keeps what
     * they earned in v3 on top of their 2.x balance: {@code v3 + 2.x - starting balance}.
     */
    private String currency(String id, String legacyTable, String amountColumn, String nameColumn,
                            String v3Name, double starting, boolean whole) throws Exception {
        if (!source.hasTable(legacyTable)) {
            commit(id, List.of());
            return "no " + legacyTable + " table";
        }
        String table = db.table(v3Name);
        Map<String, Double> existing = new HashMap<>();
        db.query("SELECT uuid, balance FROM " + table, row -> existing.put(row.getString(1), row.getDouble(2)));
        List<Write> writes = new ArrayList<>();
        int[] merged = {0};
        String name = nameColumn != null && source.hasColumn(legacyTable, nameColumn) ? ", " + nameColumn : "";
        source.each("SELECT uuid, " + amountColumn + name + " FROM " + legacyTable, row -> {
            UUID uuid = uuid(row.getString(1));
            if (uuid == null) {
                return;
            }
            double legacy = row.getDouble(2);
            Double current = existing.get(uuid.toString());
            double value = current == null ? legacy : current + legacy - starting;
            value = whole ? Math.round(value) : Math.round(value * 100) / 100.0;
            if (current != null) {
                merged[0]++;
                note(uuid + ": v3 " + current + " + 2.x " + legacy + " - starting " + starting + " = " + value);
                writes.add(new Write("UPDATE " + table + " SET balance = ? WHERE uuid = ?", value, uuid));
            } else {
                String playerName = name.isEmpty() ? names.get(uuid) : row.getString(3);
                writes.add(new Write("INSERT INTO " + table + " (uuid, name, balance) VALUES (?, ?, ?)",
                        uuid, truncate(playerName != null ? playerName : names.get(uuid), 16), value));
            }
        });
        commit(id, writes);
        return writes.size() + " balances into " + table + " (" + merged[0] + " added to an existing v3 balance)";
    }

    // ---- homes -----------------------------------------------------------------------------

    private String homes(String id) throws Exception {
        if (!source.hasTable("player_homes")) {
            commit(id, List.of());
            return "no player_homes table";
        }
        String table = db.table("homes");
        Map<String, Set<Integer>> slots = new HashMap<>();
        Map<String, Set<String>> homeNames = new HashMap<>();
        db.query("SELECT uuid, slot, name FROM " + table, row -> {
            slots.computeIfAbsent(row.getString(1), k -> new HashSet<>()).add(row.getInt(2));
            if (row.getString(3) != null) {
                homeNames.computeIfAbsent(row.getString(1), k -> new HashSet<>()).add(row.getString(3).toLowerCase(Locale.ROOT));
            }
            return null;
        });
        Predicate<String> thisServer = serverFilter("player_homes", "survival-1");
        boolean hasServer = source.hasColumn("player_homes", "server_id");
        List<Write> writes = new ArrayList<>();
        int[] skipped = {0};
        source.each("SELECT uuid, home_number, world, x, y, z, yaw, pitch, name" + (hasServer ? ", server_id" : "")
                + " FROM player_homes ORDER BY uuid, home_number", row -> {
            UUID uuid = uuid(row.getString("uuid"));
            String location = location(row, "");
            if (uuid == null || location == null || (hasServer && !thisServer.test(row.getString("server_id")))) {
                skipped[0]++;
                return;
            }
            String key = uuid.toString();
            String name = row.getString("name");
            name = name == null || name.isBlank() ? null : truncate(name.trim(), 64);
            Set<String> taken = homeNames.computeIfAbsent(key, k -> new HashSet<>());
            if (name != null && !taken.add(name.toLowerCase(Locale.ROOT))) {
                skipped[0]++;
                note(key + ": home '" + name + "' skipped, a v3 home already has that name");
                return;
            }
            Set<Integer> used = slots.computeIfAbsent(key, k -> new HashSet<>());
            int slot = Math.max(1, row.getInt("home_number"));
            while (used.contains(slot)) {
                slot++;
            }
            used.add(slot);
            writes.add(new Write("INSERT INTO " + table + " (uuid, slot, name, location) VALUES (?, ?, ?, ?)",
                    uuid, slot, name, location));
        });
        commit(id, writes);
        return writes.size() + " homes (" + skipped[0] + " skipped)";
    }

    // ---- bans ------------------------------------------------------------------------------

    private String bans(String id) throws Exception {
        File file = source.file("bans.json");
        if (!file.isFile()) {
            commit(id, List.of());
            return "no bans.json";
        }
        JsonElement root;
        try (Reader reader = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            root = JsonParser.parseReader(reader);
        }
        List<Map.Entry<String, JsonObject>> entries = new ArrayList<>();
        if (root.isJsonObject()) {
            root.getAsJsonObject().entrySet().forEach(entry -> {
                if (entry.getValue().isJsonObject()) {
                    entries.add(Map.entry(entry.getKey(), entry.getValue().getAsJsonObject()));
                }
            });
        } else if (root.isJsonArray()) {
            root.getAsJsonArray().forEach(element -> {
                if (element.isJsonObject()) {
                    entries.add(Map.entry("", element.getAsJsonObject()));
                }
            });
        }
        String sql = insertIgnore("bans", "ban_id", "uuid", "name", "reason", "staff", "created", "expires", "active");
        long now = System.currentTimeMillis();
        List<Write> writes = new ArrayList<>();
        int ipBans = 0;
        for (Map.Entry<String, JsonObject> entry : entries) {
            JsonObject ban = entry.getValue();
            UUID uuid = uuid(string(ban, "playerUUID", entry.getKey()));
            if (uuid == null) {
                note("ban without a valid UUID skipped: " + ban);
                continue;
            }
            long created = millis(number(ban, "bannedAt", now));
            long expires = number(ban, "expires", -1);
            expires = expires <= 0 ? 0 : millis(expires);
            boolean active = expires == 0 || expires > now;
            String banId = string(ban, "banId", null);
            if (banId == null || banId.isBlank()) {
                banId = "V2-" + uuid.toString().substring(0, 8) + "-" + created;
            }
            if (string(ban, "ip", null) != null) {
                ipBans++;
            }
            writes.add(new Write(sql, truncate(banId, 32), uuid, truncate(string(ban, "playerName", names.get(uuid)), 16),
                    string(ban, "reason", "Banned"), truncate(string(ban, "bannedBy", "Console"), 16), created, expires, active));
        }
        if (ipBans > 0) {
            note(ipBans + " ban(s) also blocked an IP address; v3 bans players only, so the IP part was not carried over");
        }
        commit(id, writes);
        return writes.size() + " bans";
    }

    private static String string(JsonObject object, String key, String fallback) {
        JsonElement value = object.get(key);
        return value == null || value.isJsonNull() ? fallback : value.getAsString();
    }

    private static long number(JsonObject object, String key, long fallback) {
        JsonElement value = object.get(key);
        if (value == null || value.isJsonNull()) {
            return fallback;
        }
        try {
            return value.getAsLong();
        } catch (RuntimeException exception) {
            return fallback;
        }
    }

    // ---- teams -----------------------------------------------------------------------------

    private record LegacyMember(UUID uuid, long joined) {
    }

    private String teams(String id) throws Exception {
        if (!source.hasTable("teams")) {
            commit(id, List.of());
            return "no teams table";
        }
        String teamTable = db.table("teams");
        String memberTable = db.table("team_members");
        Set<String> keys = new HashSet<>(db.query("SELECT team_key FROM " + teamTable, row -> row.getString(1)));
        Set<String> members = new HashSet<>(db.query("SELECT uuid FROM " + memberTable, row -> row.getString(1)));
        Map<String, List<LegacyMember>> legacyMembers = new HashMap<>();
        if (source.hasTable("team_members")) {
            source.each("SELECT team_name, player_uuid, joined_at FROM team_members", row -> {
                UUID uuid = uuid(row.getString(2));
                if (uuid != null) {
                    legacyMembers.computeIfAbsent(row.getString(1), k -> new ArrayList<>()).add(new LegacyMember(uuid, row.getLong(3)));
                }
            });
        }
        Map<String, Set<UUID>> managers = new HashMap<>();
        if (source.hasTable("team_permissions")) {
            source.each("SELECT team_name, player_uuid, can_invite, can_kick, can_toggle_pvp, can_set_home FROM team_permissions", row -> {
                if (row.getBoolean(3) || row.getBoolean(4) || row.getBoolean(5) || row.getBoolean(6)) {
                    UUID uuid = uuid(row.getString(2));
                    if (uuid != null) {
                        managers.computeIfAbsent(row.getString(1), k -> new HashSet<>()).add(uuid);
                    }
                }
            });
        }
        boolean hasDisplay = source.hasColumn("teams", "display_name");
        List<Write> writes = new ArrayList<>();
        int[] counts = {0, 0};
        source.each("SELECT * FROM teams", row -> {
            String legacyName = row.getString("name");
            String display = hasDisplay && row.getString("display_name") != null ? row.getString("display_name") : legacyName;
            String key = Text.strip(display).toLowerCase(Locale.ROOT);
            UUID leader = uuid(row.getString("leader_uuid"));
            if (leader == null || key.isBlank() || key.length() > 32) {
                note("team '" + legacyName + "' skipped: invalid leader or name");
                return;
            }
            if (keys.contains(key)) {
                note("team '" + legacyName + "' skipped: a v3 team with that name exists");
                return;
            }
            if (members.contains(leader.toString())) {
                note("team '" + legacyName + "' skipped: its leader " + leader + " is already in a v3 team");
                return;
            }
            keys.add(key);
            members.add(leader.toString());
            String home = location(row, "team_home_");
            writes.add(new Write("INSERT INTO " + teamTable + " (team_key, name, leader, created, pvp, home) VALUES (?, ?, ?, ?, ?, ?)",
                    key, truncate(display, 64), leader, row.getLong("created_at"), row.getBoolean("pvp_enabled"), home));
            long leaderJoined = row.getLong("created_at");
            for (LegacyMember member : legacyMembers.getOrDefault(legacyName, List.of())) {
                if (member.uuid().equals(leader)) {
                    leaderJoined = member.joined();
                    continue;
                }
                if (!members.add(member.uuid().toString())) {
                    note(member.uuid() + " not added to team '" + legacyName + "': already in another team");
                    continue;
                }
                String role = managers.getOrDefault(legacyName, Set.of()).contains(member.uuid()) ? "MANAGER" : "MEMBER";
                writes.add(new Write("INSERT INTO " + memberTable + " (uuid, team_key, role, name, joined) VALUES (?, ?, ?, ?, ?)",
                        member.uuid(), key, role, truncate(names.get(member.uuid()), 16), member.joined()));
                counts[1]++;
            }
            writes.add(new Write("INSERT INTO " + memberTable + " (uuid, team_key, role, name, joined) VALUES (?, ?, ?, ?, ?)",
                    leader, key, "LEADER", truncate(names.get(leader), 16), leaderJoined));
            counts[0]++;
            counts[1]++;
            if (!display.matches("[A-Za-z0-9_]{3,16}")) {
                note("team '" + display + "' imported, but its name does not fit v3 team-name rules; members can rename it");
            }
        });
        commit(id, writes);
        return counts[0] + " teams, " + counts[1] + " members (team permissions become the MANAGER role)";
    }

    // ---- ender chests and inventories ------------------------------------------------------

    private String enderChests(String id) throws Exception {
        boolean extras = source.hasTable("donut_enderchest");
        boolean staff = source.hasTable("donut_staff_enderchest_cache");
        if (!extras && !staff) {
            commit(id, List.of());
            return "no ender chest tables";
        }
        String table = db.table("enderchests");
        Map<String, String> existing = new HashMap<>();
        Map<String, Boolean> existingPending = new HashMap<>();
        db.query("SELECT uuid, contents, pending FROM " + table, row -> {
            existing.put(row.getString(1), row.getString(2));
            existingPending.put(row.getString(1), row.getInt(3) != 0);
            return null;
        });
        Map<UUID, ItemStack[]> chests = new LinkedHashMap<>();
        Map<UUID, Boolean> pending = new HashMap<>();
        if (extras) {
            source.each("SELECT uuid, extra_items FROM donut_enderchest", row -> {
                UUID uuid = uuid(row.getString(1));
                if (uuid == null) {
                    return;
                }
                ItemStack[] decoded = LegacyItems.bukkitArray(row.getString(2));
                ItemStack[] chest = new ItemStack[54];
                // 2.x kept only the rows past the vanilla 27 slots here; the vanilla slots stay in player data.
                int offset = decoded.length >= 54 ? 0 : 27;
                System.arraycopy(decoded, 0, chest, offset, Math.min(decoded.length, 54 - offset));
                chests.put(uuid, chest);
            });
        }
        if (staff) {
            source.each("SELECT uuid, contents FROM donut_staff_enderchest_cache WHERE pending_offline_edit = 1", row -> {
                UUID uuid = uuid(row.getString(1));
                if (uuid == null) {
                    return;
                }
                ItemStack[] decoded = LegacyItems.lengthPrefixedArray(row.getString(2));
                ItemStack[] chest = new ItemStack[54];
                System.arraycopy(decoded, 0, chest, 0, Math.min(decoded.length, 54));
                chests.put(uuid, chest);
                pending.put(uuid, true);
            });
        }
        List<Write> writes = new ArrayList<>();
        String upsert = db.upsert(table, new String[]{"uuid"}, new String[]{"contents", "pending", "updated"});
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, ItemStack[]> entry : chests.entrySet()) {
            String key = entry.getKey().toString();
            ItemStack[] chest = entry.getValue();
            boolean isPending = pending.getOrDefault(entry.getKey(), false);
            if (ItemCodec.isEmpty(chest)) {
                continue;
            }
            if (existing.containsKey(key)) {
                ItemStack[] current = ItemCodec.decode(existing.get(key), 54);
                boolean extrasFree = true;
                for (int i = 27; i < 54; i++) {
                    extrasFree &= current[i] == null;
                }
                if (isPending || !extrasFree) {
                    note(key + ": 2.x ender chest " + (isPending ? "staff edit" : "extra rows") + " skipped, the v3 chest already holds items there");
                    continue;
                }
                System.arraycopy(chest, 27, current, 27, 27);
                chest = current;
                isPending = existingPending.getOrDefault(key, false);
            }
            writes.add(new Write(upsert, entry.getKey(), ItemCodec.encode(chest), isPending, now));
        }
        commit(id, writes);
        return writes.size() + " ender chests";
    }

    private record Inventory(ItemStack[] contents, long savedAt, boolean pending) {
    }

    private String inventories(String id) throws Exception {
        String table = db.table("inventories");
        Set<String> existing = new HashSet<>(db.query("SELECT uuid FROM " + table, row -> row.getString(1)));
        Map<UUID, Inventory> inventories = new LinkedHashMap<>();
        if (source.hasTable("donut_staff_inventory_cache")) {
            source.each("SELECT uuid, inventory, armor, offhand, synced_at, pending_offline_edit FROM donut_staff_inventory_cache", row -> {
                UUID uuid = uuid(row.getString(1));
                if (uuid == null) {
                    return;
                }
                ItemStack[] contents = new ItemStack[41];
                LegacyItems.copy(nullSafe(LegacyItems.lengthPrefixedArray(row.getString(2))), 0, contents, 0, 36);
                LegacyItems.copy(nullSafe(LegacyItems.lengthPrefixedArray(row.getString(3))), 0, contents, 36, 4);
                contents[40] = LegacyItems.lengthPrefixedItem(row.getString(4));
                inventories.put(uuid, new Inventory(contents, row.getLong(5), row.getInt(6) != 0));
            });
        }
        // With cross-server sync on, 2.x saved the inventory here on every quit; otherwise vanilla player data is current.
        if (source.hasTable("crossserver_inventory") && source.getConfig().getBoolean("cross-server.inventory-sync", false)) {
            source.each("SELECT uuid, inventory, armor, offhand, saved_at FROM crossserver_inventory", row -> {
                UUID uuid = uuid(row.getString(1));
                Inventory cached = uuid == null ? null : inventories.get(uuid);
                if (uuid == null || (cached != null && (cached.pending() || cached.savedAt() >= row.getLong(5)))) {
                    return;
                }
                ItemStack[] contents = new ItemStack[41];
                LegacyItems.copy(nullSafe(LegacyItems.bukkitArray(row.getString(2))), 0, contents, 0, 36);
                LegacyItems.copy(nullSafe(LegacyItems.bukkitArray(row.getString(3))), 0, contents, 36, 4);
                LegacyItems.copy(nullSafe(LegacyItems.bukkitArray(row.getString(4))), 0, contents, 40, 1);
                inventories.put(uuid, new Inventory(contents, row.getLong(5), false));
            });
        }
        List<Write> writes = new ArrayList<>();
        String sql = insertIgnore("inventories", "uuid", "contents", "pending", "updated");
        for (Map.Entry<UUID, Inventory> entry : inventories.entrySet()) {
            if (existing.contains(entry.getKey().toString())) {
                if (entry.getValue().pending()) {
                    note(entry.getKey() + ": 2.x offline inventory edit skipped, the player has played on v3 since");
                }
                continue;
            }
            Inventory inventory = entry.getValue();
            writes.add(new Write(sql, entry.getKey(), ItemCodec.encode(inventory.contents()), inventory.pending(), inventory.savedAt()));
        }
        commit(id, writes);
        return writes.size() + " saved inventories for offline /invsee";
    }

    /** A list view that, unlike {@code List.of}, allows the null entries of empty slots. */
    private static List<ItemStack> nullSafe(ItemStack[] items) {
        return java.util.Arrays.asList(items);
    }

    private String inventoryBackups(String id) throws Exception {
        if (!source.hasTable("donut_inventory_snapshots")) {
            commit(id, List.of());
            return "no donut_inventory_snapshots table";
        }
        String table = db.table("inventory_backups");
        Set<String> existing = new HashSet<>(db.query("SELECT uuid, created FROM " + table,
                row -> row.getString(1) + "|" + row.getLong(2)));
        String sql = "INSERT INTO " + table + " (uuid, world, trigger_name, contents, level, created) VALUES (?, ?, ?, ?, ?, ?)";
        List<Write> writes = new ArrayList<>();
        int[] counts = {0, 0};
        long total = source.count("donut_inventory_snapshots");
        source.each("SELECT uuid, world, trigger_type, inventory_data, level, created_at FROM donut_inventory_snapshots ORDER BY id", row -> {
            String uuid = row.getString(1);
            long created = row.getLong(6);
            if (uuid(uuid) == null || !existing.add(uuid + "|" + created)) {
                return;
            }
            LegacyItems.Snapshot snapshot;
            try {
                snapshot = LegacyItems.snapshot(row.getString(4));
            } catch (IOException | RuntimeException exception) {
                counts[1]++;
                note("backup of " + uuid + " at " + created + " could not be decoded: " + exception.getMessage());
                return;
            }
            ItemStack[] contents = new ItemStack[41];
            // 2.x contents start with the 36 storage slots; armour and off hand are stored separately.
            LegacyItems.copy(snapshot.contents(), 0, contents, 0, 36);
            LegacyItems.copy(snapshot.armor(), 0, contents, 36, 4);
            contents[40] = snapshot.offHand();
            String trigger = row.getString(3) == null ? "unknown" : row.getString(3).toLowerCase(Locale.ROOT);
            writes.add(new Write(sql, uuid, truncate(row.getString(2), 64), truncate(trigger, 16), ItemCodec.encode(contents),
                    row.getInt(5), created));
            counts[0]++;
            if (writes.size() >= CHUNK) {
                commitChunk(writes);
                if (counts[0] % (CHUNK * 20) == 0) {
                    plugin.logInfo("2.x import: " + counts[0] + "/" + total + " inventory backups...");
                }
            }
        });
        commitChunk(writes);
        mark(id);
        return counts[0] + " inventory backups (" + counts[1] + " undecodable)";
    }

    // ---- locations and staff state ---------------------------------------------------------

    private String backHistory(String id) throws Exception {
        if (!source.hasTable("donut_back_history")) {
            commit(id, List.of());
            return "no donut_back_history table";
        }
        String table = db.table("back_history");
        Set<String> existing = new HashSet<>(db.query("SELECT DISTINCT uuid FROM " + table, row -> row.getString(1)));
        int size = Math.max(1, plugin.getConf().integer("back.history-size", 5));
        String sql = insertIgnore("back_history", "uuid", "position", "location");
        List<Write> writes = new ArrayList<>();
        source.each("SELECT * FROM donut_back_history ORDER BY uuid, slot", row -> {
            UUID uuid = uuid(row.getString("uuid"));
            int position = row.getInt("slot") - 1;
            String location = location(row, "");
            if (uuid != null && location != null && position >= 0 && position < size && !existing.contains(uuid.toString())) {
                writes.add(new Write(sql, uuid, position, location));
            }
        });
        commit(id, writes);
        return writes.size() + " /back entries";
    }

    private String locations(String id) throws Exception {
        String sql = insertIgnore("player_locations", "uuid", "kind", "location", "updated");
        long now = System.currentTimeMillis();
        List<Write> writes = new ArrayList<>();
        if (source.hasTable("donut_player_locations")) {
            source.each("SELECT * FROM donut_player_locations WHERE kind IN ('LOGOUT', 'DEATH')", row -> {
                UUID uuid = uuid(row.getString("uuid"));
                String location = location(row, "");
                if (uuid != null && location != null) {
                    writes.add(new Write(sql, uuid, row.getString("kind"), location, now));
                }
            });
        }
        if (source.hasColumn("donut_staff_offline_state", "pending_world")) {
            source.each("SELECT * FROM donut_staff_offline_state WHERE pending_world IS NOT NULL", row -> {
                UUID uuid = uuid(row.getString("uuid"));
                String location = location(row, "pending_");
                if (uuid != null && location != null) {
                    writes.add(new Write(sql, uuid, "PENDING", location, now));
                }
            });
        }
        commit(id, writes);
        return writes.size() + " logout/death/queued-teleport locations";
    }

    /**
     * 2.x kept one row per player: god mode (always cleared on quit), staff flight (kept
     * only when the player logged out flying), the last /gamemode and /flyspeed (both also
     * in vanilla player data), and heal/feed/air queued by staff for the next join. Only
     * flight and the queued actions carry information vanilla data does not.
     */
    private String staffState(String id) throws Exception {
        if (!source.hasTable("donut_staff_offline_state")) {
            commit(id, List.of());
            return "no donut_staff_offline_state table";
        }
        String pendingSql = insertIgnore("staff_pending", "uuid", "action", "value");
        String stateSql = insertIgnore("staff_state", "uuid", "god", "fly", "frozen");
        boolean hasFly = source.hasColumn("donut_staff_offline_state", "fly_enabled");
        List<Write> writes = new ArrayList<>();
        source.each("SELECT * FROM donut_staff_offline_state", row -> {
            UUID uuid = uuid(row.getString("uuid"));
            if (uuid == null) {
                return;
            }
            if (hasFly && row.getBoolean("fly_enabled")) {
                writes.add(new Write(stateSql, uuid, false, true, false));
            }
            for (String[] flag : new String[][]{{"heal_on_join", "HEAL"}, {"feed_on_join", "FEED"}, {"air_on_join", "AIR"}}) {
                if (source.hasColumn("donut_staff_offline_state", flag[0]) && row.getBoolean(flag[0])) {
                    writes.add(new Write(pendingSql, uuid, flag[1], "true"));
                }
            }
        });
        commit(id, writes);
        return writes.size() + " rows (staff flight, queued heal/feed/air; game mode and fly speed stay in vanilla player data)";
    }

    // ---- settings, tags, nicknames, streamers, stats --------------------------------------

    private String settings(String id) throws Exception {
        Map<Integer, String> slots = new HashMap<>(DEFAULT_SETTING_SLOTS);
        // Only a moved 2.x layout counts; the data folder's own guis/settings.yml is v3's, with different slots.
        File layout = new File(source.getLegacyFolder(), "guis/settings.yml");
        if (!source.getLegacyFolder().equals(plugin.getDataFolder()) && layout.isFile()) {
            ConfigurationSection items = YamlConfiguration.loadConfiguration(layout).getConfigurationSection("items");
            if (items != null) {
                slots.clear();
                for (String key : items.getKeys(false)) {
                    int slot = items.getInt(key + ".slot", -1);
                    if (slot >= 0) {
                        slots.put(slot, key);
                    }
                }
            }
        }
        String sql = insertIgnore("player_settings", "uuid", "setting", "enabled");
        List<Write> writes = new ArrayList<>();
        Map<String, Integer> unknown = new HashMap<>();
        if (source.hasTable("player_settings")) {
            source.each("SELECT uuid, slot, enabled FROM player_settings", row -> {
                UUID uuid = uuid(row.getString(1));
                String key = slots.get(row.getInt(2));
                Setting setting = setting(key);
                if (uuid == null || setting == null) {
                    unknown.merge(key == null ? "slot " + row.getInt(2) : key, 1, Integer::sum);
                    return;
                }
                writes.add(new Write(sql, uuid, setting.name().toLowerCase(Locale.ROOT), row.getBoolean(3)));
            });
        }
        if (source.hasTable("player_tpauto")) {
            source.each("SELECT uuid, enabled FROM player_tpauto", row -> {
                UUID uuid = uuid(row.getString(1));
                if (uuid != null) {
                    writes.add(new Write(sql, uuid, "tpa_auto_accept", row.getBoolean(2)));
                }
            });
        }
        if (!unknown.isEmpty()) {
            note("settings with no v3 equivalent, not imported: " + unknown);
        }
        commit(id, writes);
        return writes.size() + " player settings";
    }

    private static Setting setting(String key) {
        if (key == null) {
            return null;
        }
        try {
            return Setting.valueOf(key.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private String tags(String id) throws Exception {
        List<Write> writes = new ArrayList<>();
        copyInto(writes, "donut_chat_tags", "SELECT tag_id, display FROM donut_chat_tags", "tags", "tag_id", "display");
        copyInto(writes, "donut_chat_tag_groups", "SELECT group_id FROM donut_chat_tag_groups", "tag_groups", "group_id");
        copyInto(writes, "donut_chat_tag_group_members", "SELECT group_id, tag_id FROM donut_chat_tag_group_members",
                "tag_group_members", "group_id", "tag_id");
        copyInto(writes, "donut_chat_tag_grants", "SELECT uuid, tag_id FROM donut_chat_tag_grants", "tag_grants", "uuid", "tag_id");
        copyInto(writes, "donut_chat_tag_active", "SELECT uuid, tag_id FROM donut_chat_tag_active WHERE tag_id IS NOT NULL",
                "tag_active", "uuid", "tag_id");
        commit(id, writes);
        return writes.size() + " tag rows (tags, groups, grants, selected tags)";
    }

    private String nicknames(String id) throws Exception {
        if (!source.hasTable("donut_player_nicks")) {
            commit(id, List.of());
            return "no donut_player_nicks table";
        }
        String sql = insertIgnore("nicknames", "uuid", "nickname");
        List<Write> writes = new ArrayList<>();
        source.each("SELECT uuid, nickname FROM donut_player_nicks", row -> {
            if (uuid(row.getString(1)) != null && row.getString(2) != null && !row.getString(2).isBlank()) {
                writes.add(new Write(sql, row.getString(1), truncate(row.getString(2), 128)));
            }
        });
        commit(id, writes);
        return writes.size() + " nicknames";
    }

    /** Copies rows column for column; rows whose key already exists in v3 are left alone. */
    private void copyInto(List<Write> writes, String legacyTable, String select, String v3Table, String... columns) throws Exception {
        if (!source.hasTable(legacyTable)) {
            return;
        }
        String sql = insertIgnore(v3Table, columns);
        source.each(select, row -> {
            Object[] values = new Object[columns.length];
            for (int i = 0; i < columns.length; i++) {
                values[i] = row.getObject(i + 1);
            }
            writes.add(new Write(sql, values));
        });
    }

    private String streamers(String id) throws Exception {
        if (!source.hasTable("donut_streamers")) {
            commit(id, List.of());
            return "no donut_streamers table";
        }
        String sql = insertIgnore("streamers", "uuid", "name", "added");
        long now = System.currentTimeMillis();
        List<Write> writes = new ArrayList<>();
        source.each("SELECT uuid, player_name FROM donut_streamers", row -> {
            if (uuid(row.getString(1)) != null) {
                writes.add(new Write(sql, row.getString(1), truncate(row.getString(2), 16), now));
            }
        });
        commit(id, writes);
        return writes.size() + " streamers";
    }

    /** AFK time and block counters; v3 keeps adding to them. Kills, deaths and playtime come from vanilla. */
    private String stats(String id) throws Exception {
        Map<UUID, long[]> totals = new LinkedHashMap<>();
        if (source.hasTable("donut_afk")) {
            source.each("SELECT uuid, afk_time_ms FROM donut_afk", row -> {
                UUID uuid = uuid(row.getString(1));
                if (uuid != null && row.getLong(2) > 0) {
                    totals.computeIfAbsent(uuid, k -> new long[3])[0] += row.getLong(2);
                }
            });
        }
        if (source.hasColumn("player_stats", "blocks_broken")) {
            String season = source.hasColumn("player_stats", "season_id")
                    ? " WHERE season_id = (SELECT MAX(season_id) FROM player_stats)" : "";
            source.each("SELECT uuid, blocks_broken, blocks_placed FROM player_stats" + season, row -> {
                UUID uuid = uuid(row.getString(1));
                if (uuid != null && (row.getLong(2) > 0 || row.getLong(3) > 0)) {
                    long[] counts = totals.computeIfAbsent(uuid, k -> new long[3]);
                    counts[1] += row.getLong(2);
                    counts[2] += row.getLong(3);
                }
            });
        }
        String table = db.table("player_stats");
        Set<String> existing = new HashSet<>(db.query("SELECT uuid FROM " + table, row -> row.getString(1)));
        List<Write> writes = new ArrayList<>();
        for (Map.Entry<UUID, long[]> entry : totals.entrySet()) {
            long[] counts = entry.getValue();
            if (existing.contains(entry.getKey().toString())) {
                writes.add(new Write("UPDATE " + table + " SET afk_ms = afk_ms + ?, blocks_broken = blocks_broken + ?, "
                        + "blocks_placed = blocks_placed + ? WHERE uuid = ?", counts[0], counts[1], counts[2], entry.getKey()));
            } else {
                writes.add(new Write("INSERT INTO " + table + " (uuid, name, afk_ms, blocks_broken, blocks_placed) VALUES (?, ?, ?, ?, ?)",
                        entry.getKey(), truncate(names.get(entry.getKey()), 16), counts[0], counts[1], counts[2]));
            }
        }
        commit(id, writes);
        return writes.size() + " players' AFK time and block counts";
    }

    // ---- reports and the credit shop -------------------------------------------------------

    private String reports(String id) throws Exception {
        if (!source.hasTable("donut_reports")) {
            commit(id, List.of());
            return "no donut_reports table";
        }
        String table = db.table("reports");
        Set<String> existing = new HashSet<>(db.query("SELECT reporter, created FROM " + table,
                row -> row.getString(1) + "|" + row.getLong(2)));
        List<Write> writes = new ArrayList<>();
        source.each("SELECT reporter_uuid, reporter_name, reported_name, reason, created_at FROM donut_reports", row -> {
            UUID reporter = uuid(row.getString(1));
            UUID target = resolve(row.getString(3));
            if (reporter == null || target == null) {
                note("report by " + row.getString(2) + " against " + row.getString(3) + " skipped: "
                        + (reporter == null ? "invalid reporter" : "no UUID known for " + row.getString(3)));
                return;
            }
            if (!existing.add(reporter + "|" + row.getLong(5))) {
                return;
            }
            writes.add(new Write("INSERT INTO " + table + " (reporter, reporter_name, target, target_name, reason, created) "
                    + "VALUES (?, ?, ?, ?, ?, ?)", reporter, truncate(row.getString(2), 16), target,
                    truncate(row.getString(3), 16), row.getString(4), row.getLong(5)));
        });
        commit(id, writes);
        return writes.size() + " open reports";
    }

    private String creditShop(String id) throws Exception {
        List<Write> writes = new ArrayList<>();
        copyInto(writes, "donut_credits_shop_tags", "SELECT tag_id, enabled, price FROM donut_credits_shop_tags",
                "credit_shop_tags", "tag_id", "enabled", "price");
        if (source.hasTable("donut_credits_shop_packages")) {
            String sql = insertIgnore("credit_shop_packages", "package_id", "display_name", "icon", "price", "enabled", "sort_order");
            source.each("SELECT package_id, display_name, price, enabled, sort_order FROM donut_credits_shop_packages", row ->
                    writes.add(new Write(sql, row.getString(1), row.getString(2), "CHEST", row.getLong(3), row.getBoolean(4), row.getInt(5))));
        }
        if (source.hasTable("donut_credits_shop_commands")) {
            String table = db.table("credit_shop_commands");
            Set<String> existing = new HashSet<>(db.query("SELECT package_id, command FROM " + table,
                    row -> row.getString(1) + "|" + row.getString(2)));
            source.each("SELECT package_id, priority, command FROM donut_credits_shop_commands ORDER BY priority, id", row -> {
                String command = row.getString(3);
                command = command != null && command.startsWith("/") ? command.substring(1) : command;
                if (command != null && existing.add(row.getString(1) + "|" + command)) {
                    writes.add(new Write("INSERT INTO " + table + " (package_id, priority, command) VALUES (?, ?, ?)",
                            row.getString(1), row.getInt(2), command));
                }
            });
        }
        commit(id, writes);
        return writes.size() + " credit shop rows (packages get a chest icon; set icons with /creditseditor)";
    }

    // ---- YAML-backed data ------------------------------------------------------------------

    private String warps(String id) throws Exception {
        if (!source.hasTable("warps")) {
            commit(id, List.of());
            return "no warps table";
        }
        Predicate<String> thisServer = serverFilter("warps", "server-1");
        boolean hasServer = source.hasColumn("warps", "server_id");
        YamlFile file = new YamlFile("data/warps.yml", false);
        int[] count = {0};
        source.each("SELECT * FROM warps", row -> {
            String name = row.getString("name") == null ? "" : row.getString("name").toLowerCase(Locale.ROOT);
            String location = location(row, "");
            if (location == null || (hasServer && !thisServer.test(row.getString("server_id")))) {
                return;
            }
            if (!name.matches("[a-z0-9_-]{1,32}")) {
                note("warp '" + row.getString("name") + "' skipped: v3 warp names are 1-32 of a-z 0-9 _ -");
                return;
            }
            if (file.getYaml().contains("warps." + name)) {
                note("warp '" + name + "' skipped: it already exists in v3");
                return;
            }
            file.getYaml().set("warps." + name + ".location", location);
            count[0]++;
        });
        if (count[0] > 0) {
            file.save();
            wrote = true;
        }
        mark(id);
        return count[0] + " warps";
    }

    private String spawns(String id) throws Exception {
        YamlFile file = new YamlFile("data/spawns.yml", false);
        int count = 0;
        if (source.hasTable("spawns") && source.count("spawns") > 0) {
            Predicate<String> thisServer = serverFilter("spawns", "survival-1");
            List<String[]> rows = new ArrayList<>();
            source.each("SELECT * FROM spawns ORDER BY spawn_id", row -> {
                if (!thisServer.test(row.getString("server_id"))) {
                    return;
                }
                String world = row.getString("world");
                String region = null;
                if (row.getObject("bound_min_x") != null && row.getObject("bound_max_x") != null) {
                    region = new Cuboid(world, (int) Math.floor(row.getDouble("bound_min_x")), (int) Math.floor(row.getDouble("bound_min_y")),
                            (int) Math.floor(row.getDouble("bound_min_z")), (int) Math.floor(row.getDouble("bound_max_x")),
                            (int) Math.floor(row.getDouble("bound_max_y")), (int) Math.floor(row.getDouble("bound_max_z"))).serialize();
                }
                rows.add(new String[]{String.valueOf(row.getInt("spawn_id")), location(row, ""), region,
                        String.valueOf(row.getInt("max_players"))});
            });
            for (String[] spawn : rows) {
                count += putSpawn(file, spawn[0], spawn[1], spawn[2], Integer.parseInt(spawn[3]));
            }
        } else {
            File legacy = source.file("spawns.yml");
            if (legacy.isFile()) {
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(legacy);
                for (String key : yaml.getKeys(false)) {
                    ConfigurationSection spawn = yaml.getConfigurationSection(key);
                    if (spawn == null || spawn.getString("world") == null) {
                        continue;
                    }
                    String location = new StoredLocation(spawn.getString("world"), spawn.getDouble("x"), spawn.getDouble("y"),
                            spawn.getDouble("z"), (float) spawn.getDouble("yaw"), (float) spawn.getDouble("pitch")).serialize();
                    count += putSpawn(file, key, location, null, spawn.getInt("max-players", 100));
                }
            }
        }
        if (count > 0) {
            file.save();
            wrote = true;
        }
        mark(id);
        return count + " spawns";
    }

    private int putSpawn(YamlFile file, String id, String location, String region, int maxPlayers) {
        if (location == null) {
            return 0;
        }
        String path = "spawns." + id;
        if (file.getYaml().contains(path)) {
            note("spawn " + id + " skipped: it already exists in v3");
            return 0;
        }
        file.getYaml().set(path + ".location", location);
        file.getYaml().set(path + ".region", region);
        file.getYaml().set(path + ".max-players", maxPlayers);
        return 1;
    }

    private String aliases(String id) throws Exception {
        if (!source.hasTable("donut_custom_aliases")) {
            commit(id, List.of());
            return "no donut_custom_aliases table";
        }
        Map<String, List<String>> commands = new HashMap<>();
        Set<String> branched = new HashSet<>();
        if (source.hasTable("donut_custom_alias_commands")) {
            boolean hasBranch = source.hasColumn("donut_custom_alias_commands", "branch_key");
            source.each("SELECT alias_name, " + (hasBranch ? "branch_key" : "''") + ", command_line FROM donut_custom_alias_commands "
                    + "ORDER BY alias_name, line_order", row -> {
                String branch = row.getString(2);
                if (branch != null && !branch.isEmpty()) {
                    branched.add(row.getString(1));
                    return;
                }
                commands.computeIfAbsent(row.getString(1).toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(row.getString(3));
            });
        }
        YamlFile file = new YamlFile("aliases.yml", false);
        int[] count = {0};
        source.each("SELECT * FROM donut_custom_aliases", row -> {
            String name = row.getString("alias_name").toLowerCase(Locale.ROOT);
            if (!name.matches("[a-z0-9_-]+") || file.getYaml().contains("aliases." + name)) {
                note("alias '" + name + "' skipped: " + (name.matches("[a-z0-9_-]+") ? "it already exists in v3" : "unsupported name"));
                return;
            }
            // 2.x checked a permission only with requires_perm set: the stored node, else donutalias.use.<alias>,
            // which is what v3's "default" means.
            String node = row.getString("permission_node");
            boolean requiresPermission = source.hasColumn("donut_custom_aliases", "requires_perm") && row.getBoolean("requires_perm");
            String permission = !requiresPermission ? "" : node != null && !node.isBlank() ? node : "default";
            List<String> lines = new ArrayList<>();
            for (String line : commands.getOrDefault(name, List.of())) {
                String translated = aliasLine(line);
                if (translated == null) {
                    note("alias '" + name + "': line '" + line + "' uses 2.x alias syntax v3 does not support; left out");
                } else {
                    lines.add(translated);
                }
            }
            String completions = row.getString("tab_completes");
            String path = "aliases." + name;
            file.getYaml().set(path + ".enabled", true);
            file.getYaml().set(path + ".permission", permission);
            file.getYaml().set(path + ".commands", lines);
            file.getYaml().set(path + ".tab-complete", completions == null || completions.isBlank()
                    ? List.of() : List.of(completions.split("\n")));
            count[0]++;
        });
        if (!branched.isEmpty()) {
            note("aliases with argument branches " + branched + ": v3 aliases have one command list, so only the default branch was imported");
        }
        if (count[0] > 0) {
            file.save();
            wrote = true;
        }
        mark(id);
        return count[0] + " aliases";
    }

    /**
     * A 2.x alias line in v3 syntax, or null when it uses something v3 lacks. 2.x lines
     * could start with an action such as {@code asConsole!} or {@code msg!}; v3 knows
     * {@code console:} and {@code msg:}, and runs anything else as the player.
     */
    private static String aliasLine(String line) {
        if (line == null || line.isBlank()) {
            return null;
        }
        String trimmed = line.trim();
        String first = trimmed.split("\\s+", 2)[0];
        String rest = trimmed.length() > first.length() ? trimmed.substring(first.length()).trim() : "";
        if (first.contains("!")) {
            String action = first.substring(0, first.indexOf('!')).toLowerCase(Locale.ROOT);
            String tail = (first.substring(first.indexOf('!') + 1) + " " + rest).trim();
            return switch (action) {
                case "asconsole" -> "console:" + tail;
                case "msg" -> "msg:" + tail;
                case "asplayer", "ph", "ch" -> tail;
                default -> null;
            };
        }
        if (trimmed.startsWith("if:") || trimmed.startsWith("statement:") || trimmed.startsWith("stopdelay:")) {
            return null;
        }
        return trimmed.startsWith("/") ? trimmed.substring(1) : trimmed;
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

    /** Collection amounts add onto v3's; claimed levels stay claimed. */
    private String collections(String id) throws Exception {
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
