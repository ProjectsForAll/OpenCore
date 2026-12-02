package gg.drak.opencore.credits;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.database.Database;
import gg.drak.opencore.integration.Integrations;
import gg.drak.opencore.tags.TagModule;
import gg.drak.opencore.util.Durations;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * What {@code /creditshop} sells: existing chat tags that an admin put on sale, ranks
 * (LuckPerms groups, ordered by tier), and command packages (a price plus console
 * commands run for the buyer). Tags and ranks can also be bought for another player
 * with {@code /gift}.
 */
final class CreditShop {
    private static final long PENDING_GRANT_MILLIS = 30_000L;
    private final OpenCore plugin = OpenCore.getInstance();
    private final CreditsModule credits = OpenCore.getInstance().getCredits();
    private final TagModule tags = OpenCore.getInstance().getTags();
    private final Map<String, TagOffer> tagOffers = new ConcurrentHashMap<>();
    private final Map<String, Package> packages = new ConcurrentHashMap<>();
    private final Map<String, Rank> ranks = new ConcurrentHashMap<>();
    /**
     * Ranks just granted, by player, with the time they were granted. LuckPerms applies a
     * group asynchronously, so for a few seconds the player's groups do not show the
     * grant yet and a second purchase would be charged for nothing.
     */
    private final Map<UUID, Map<String, Long>> pendingRanks = new ConcurrentHashMap<>();
    /** Packages just bought, by player, with the time they were bought; see {@link #ownsPackage}. */
    private final Map<UUID, Map<String, Long>> pendingPackages = new ConcurrentHashMap<>();
    private String tagTable;
    private String rankTable;
    private String packageTable;
    private String commandTable;

    void enable() {
        Database db = plugin.getDatabase();
        tagTable = db.table("credit_shop_tags");
        packageTable = db.table("credit_shop_packages");
        commandTable = db.table("credit_shop_commands");
        rankTable = db.table("credit_shop_ranks");
        db.schema(
                "CREATE TABLE IF NOT EXISTS " + tagTable + " (tag_id VARCHAR(64) NOT NULL PRIMARY KEY, "
                        + "enabled INT NOT NULL DEFAULT 0, price BIGINT NOT NULL DEFAULT 0)",
                "CREATE TABLE IF NOT EXISTS " + packageTable + " (package_id VARCHAR(64) NOT NULL PRIMARY KEY, "
                        + "display_name TEXT NOT NULL, icon VARCHAR(64) NOT NULL, price BIGINT NOT NULL DEFAULT 0, "
                        + "enabled INT NOT NULL DEFAULT 0, sort_order INT NOT NULL DEFAULT 0)",
                "CREATE TABLE IF NOT EXISTS " + commandTable + " (" + db.autoIncrementKey("id") + ", "
                        + "package_id VARCHAR(64) NOT NULL, priority INT NOT NULL DEFAULT 0, command TEXT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS " + rankTable + " (rank_id VARCHAR(64) NOT NULL PRIMARY KEY, "
                        + "display_name TEXT NOT NULL, icon VARCHAR(64) NOT NULL, price BIGINT NOT NULL DEFAULT 0, "
                        + "enabled INT NOT NULL DEFAULT 0, tier INT NOT NULL DEFAULT 0, duration BIGINT NOT NULL DEFAULT 0)");
        // Rank tables from releases without time limits lack the column; 0 keeps those ranks permanent.
        db.tryStatement("ALTER TABLE " + rankTable + " ADD COLUMN duration BIGINT NOT NULL DEFAULT 0");
        // Package tables from releases without ownership checks lack the column; '' means never owned.
        db.tryStatement("ALTER TABLE " + packageTable + " ADD COLUMN owned_permission VARCHAR(255) NOT NULL DEFAULT ''");
        load();
    }

    void load() {
        Database db = plugin.getDatabase();
        tagOffers.clear();
        packages.clear();
        ranks.clear();
        db.query("SELECT tag_id, enabled, price FROM " + tagTable, row ->
                tagOffers.put(row.getString(1), new TagOffer(row.getString(1), row.getInt(2) != 0, row.getLong(3))));
        db.query("SELECT package_id, display_name, icon, price, enabled, sort_order, owned_permission FROM " + packageTable, row -> {
            String owned = row.getString(7);
            Package pack = new Package(row.getString(1), row.getString(2),
                    materialOr(row.getString(3)), row.getLong(4), row.getInt(5) != 0, row.getInt(6),
                    owned == null ? "" : owned.trim());
            return packages.put(pack.id, pack);
        });
        db.query("SELECT id, package_id, command FROM " + commandTable + " ORDER BY priority, id", row -> {
            Package pack = packages.get(row.getString(2));
            if (pack != null) {
                pack.commands.add(new PackageCommand(row.getLong(1), row.getString(3)));
            }
            return null;
        });
        db.query("SELECT rank_id, display_name, icon, price, enabled, tier, duration FROM " + rankTable, row -> {
            Rank rank = new Rank(row.getString(1), row.getString(2),
                    materialOr(row.getString(3)), row.getLong(4), row.getInt(5) != 0, row.getInt(6),
                    Math.max(0L, row.getLong(7)));
            return ranks.put(rank.id, rank);
        });
    }

    // ---- tags --------------------------------------------------------------------------

    TagOffer tagOffer(String tagId) {
        return tagOffers.getOrDefault(tagId, new TagOffer(tagId, false, 0));
    }

    List<TagOffer> tagsForSale() {
        List<TagOffer> out = new ArrayList<>();
        for (String id : tags.ids()) {
            TagOffer offer = tagOffers.get(id);
            if (offer != null && offer.enabled()) {
                out.add(offer);
            }
        }
        return out;
    }

    void saveTagOffer(TagOffer offer) {
        tagOffers.put(offer.tagId(), offer);
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                plugin.getDatabase().upsert(tagTable, new String[]{"tag_id"}, new String[]{"enabled", "price"}),
                offer.tagId(), offer.enabled(), offer.price()));
    }

    // ---- packages ----------------------------------------------------------------------

    List<Package> packages(boolean onlyEnabled) {
        return packages.values().stream()
                .filter(pack -> !onlyEnabled || pack.enabled)
                .sorted(Comparator.comparingInt((Package pack) -> pack.sortOrder).thenComparing(pack -> pack.id))
                .toList();
    }

    Package pack(String id) {
        return packages.get(id);
    }

    boolean createPackage(String id, String displayName) {
        if (packages.containsKey(id)) {
            return false;
        }
        Package pack = new Package(id, displayName, Material.CHEST, 0, false, packages.size(), "");
        packages.put(id, pack);
        savePackage(pack);
        return true;
    }

    void savePackage(Package pack) {
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                plugin.getDatabase().upsert(packageTable, new String[]{"package_id"},
                        new String[]{"display_name", "icon", "price", "enabled", "sort_order", "owned_permission"}),
                pack.id, pack.displayName, pack.icon.name(), pack.price, pack.enabled, pack.sortOrder, pack.ownedPermission));
    }

    /**
     * Whether the player already has what the package unlocks: they hold its
     * {@link Package#ownedPermission}, or bought it moments ago. Package commands such as
     * {@code lp user ... permission set} apply asynchronously, so for a few seconds after a
     * purchase the permission is not visible yet and a second click would be charged again.
     * A package without an owned permission is never owned and can be bought repeatedly.
     */
    boolean ownsPackage(Player player, Package pack) {
        if (pack.ownedPermission.isEmpty()) {
            return false;
        }
        Map<String, Long> pending = pendingPackages.get(player.getUniqueId());
        if (pending != null) {
            long cutoff = System.currentTimeMillis() - PENDING_GRANT_MILLIS;
            pending.values().removeIf(bought -> bought < cutoff);
            if (pending.isEmpty()) {
                pendingPackages.remove(player.getUniqueId(), pending);
            } else if (pending.containsKey(pack.id)) {
                return true;
            }
        }
        return player.hasPermission(pack.ownedPermission);
    }

    void deletePackage(Package pack) {
        packages.remove(pack.id);
        plugin.getDatabase().run(() -> {
            plugin.getDatabase().update("DELETE FROM " + commandTable + " WHERE package_id = ?", pack.id);
            plugin.getDatabase().update("DELETE FROM " + packageTable + " WHERE package_id = ?", pack.id);
        });
    }

    CompletableFuture<Void> addCommand(Package pack, String command) {
        String stored = command.startsWith("/") ? command.substring(1) : command;
        int priority = pack.commands.size();
        return plugin.getDatabase().supply(() -> plugin.getDatabase().insert(
                "INSERT INTO " + commandTable + " (package_id, priority, command) VALUES (?, ?, ?)",
                pack.id, priority, stored)).thenAccept(id -> pack.commands.add(new PackageCommand(id, stored)));
    }

    void removeCommand(Package pack, PackageCommand command) {
        pack.commands.remove(command);
        plugin.getDatabase().run(() -> plugin.getDatabase().update("DELETE FROM " + commandTable + " WHERE id = ?", command.id()));
    }

    /** Swaps a command with its neighbour and rewrites the stored order. */
    void moveCommand(Package pack, PackageCommand command, boolean up) {
        int index = pack.commands.indexOf(command);
        int other = up ? index - 1 : index + 1;
        if (index < 0 || other < 0 || other >= pack.commands.size()) {
            return;
        }
        pack.commands.set(index, pack.commands.get(other));
        pack.commands.set(other, command);
        List<PackageCommand> order = List.copyOf(pack.commands);
        plugin.getDatabase().run(() -> {
            for (int i = 0; i < order.size(); i++) {
                plugin.getDatabase().update("UPDATE " + commandTable + " SET priority = ? WHERE id = ?", i, order.get(i).id());
            }
        });
    }

    // ---- ranks -------------------------------------------------------------------------

    /** Ranks by tier, lowest first. */
    List<Rank> ranks(boolean onlyEnabled) {
        return ranks.values().stream()
                .filter(rank -> !onlyEnabled || rank.enabled)
                .sorted(Comparator.comparingInt((Rank rank) -> rank.tier).thenComparing(rank -> rank.id))
                .toList();
    }

    Rank rank(String id) {
        return ranks.get(id);
    }

    /** @param id the LuckPerms group the rank grants */
    boolean createRank(String id, String displayName) {
        if (ranks.containsKey(id)) {
            return false;
        }
        // A new rank takes the lowest tier no other rank holds, so it never ties with one.
        Set<Integer> taken = ranks.values().stream().map(rank -> rank.tier).collect(Collectors.toSet());
        int tier = 0;
        while (taken.contains(tier)) {
            tier++;
        }
        Rank rank = new Rank(id, displayName, Material.DIAMOND, 0, false, tier, 0L);
        ranks.put(id, rank);
        saveRank(rank);
        return true;
    }

    void saveRank(Rank rank) {
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                plugin.getDatabase().upsert(rankTable, new String[]{"rank_id"},
                        new String[]{"display_name", "icon", "price", "enabled", "tier", "duration"}),
                rank.id, rank.displayName, rank.icon.name(), rank.price, rank.enabled, rank.tier, rank.durationMillis));
    }

    void deleteRank(Rank rank) {
        ranks.remove(rank.id);
        plugin.getDatabase().run(() -> plugin.getDatabase().update("DELETE FROM " + rankTable + " WHERE rank_id = ?", rank.id));
    }

    /**
     * Whether the player is in the rank's group or in the group of any rank of the same or
     * a higher tier, since a rank below one already held would be wasted. Membership comes
     * from LuckPerms' inherited groups rather than the {@code group.<name>} permission,
     * which ops and {@code *} holders have for every group.
     */
    boolean ownsRank(Player player, Rank rank) {
        Map<String, Long> pending = pendingRanks.get(player.getUniqueId());
        if (pending != null) {
            long cutoff = System.currentTimeMillis() - PENDING_GRANT_MILLIS;
            pending.values().removeIf(granted -> granted < cutoff);
            if (pending.isEmpty()) {
                pendingRanks.remove(player.getUniqueId(), pending);
            }
            for (String id : pending.keySet()) {
                Rank granted = ranks.get(id);
                if (granted != null && granted.tier >= rank.tier) {
                    return true;
                }
            }
        }
        for (Rank other : ranks.values()) {
            if (other.tier >= rank.tier && Integrations.inGroup(player.getUniqueId(), other.id)) {
                return true;
            }
        }
        return false;
    }

    // ---- purchases ---------------------------------------------------------------------

    enum Result { SUCCESS, OWNED, INSUFFICIENT, UNAVAILABLE }

    /** {@code buyer} pays for a tag that {@code recipient} receives; they are the same player for a plain purchase. */
    Result buyTag(Player buyer, Player recipient, String tagId) {
        TagOffer offer = tagOffers.get(tagId);
        if (offer == null || !offer.enabled() || !tags.exists(tagId)) {
            return Result.UNAVAILABLE;
        }
        if (tags.canUse(recipient, tagId)) {
            return Result.OWNED;
        }
        if (!credits.getStore().withdraw(buyer.getUniqueId(), offer.price())) {
            return Result.INSUFFICIENT;
        }
        if (!tags.grant(recipient.getUniqueId(), tagId)) {
            credits.getStore().deposit(buyer.getUniqueId(), offer.price());
            return Result.OWNED;
        }
        return Result.SUCCESS;
    }

    /** {@code buyer} pays for a rank that {@code recipient} receives; they are the same player for a plain purchase. */
    Result buyRank(Player buyer, Player recipient, Rank rank) {
        if (rank == null || !rank.enabled || ranks.get(rank.id) != rank || !Integrations.luckPerms()) {
            return Result.UNAVAILABLE;
        }
        if (ownsRank(recipient, rank)) {
            return Result.OWNED;
        }
        if (!credits.getStore().withdraw(buyer.getUniqueId(), rank.price)) {
            return Result.INSUFFICIENT;
        }
        pendingRanks.computeIfAbsent(recipient.getUniqueId(), ignored -> new ConcurrentHashMap<>())
                .put(rank.id, System.currentTimeMillis());
        if (rank.durationMillis > 0) {
            Integrations.addTemporaryGroup(recipient.getUniqueId(), rank.id, rank.durationMillis);
        } else {
            Integrations.setGroup(recipient.getUniqueId(), rank.id, true);
        }
        return Result.SUCCESS;
    }

    /**
     * {@code buyer} pays for a package whose commands run for {@code recipient}; they are the
     * same player for a plain purchase.
     */
    Result buyPackage(Player buyer, Player recipient, Package pack) {
        if (pack == null || !pack.enabled || packages.get(pack.id) != pack) {
            return Result.UNAVAILABLE;
        }
        if (ownsPackage(recipient, pack)) {
            return Result.OWNED;
        }
        if (!credits.getStore().withdraw(buyer.getUniqueId(), pack.price)) {
            return Result.INSUFFICIENT;
        }
        if (!pack.ownedPermission.isEmpty()) {
            pendingPackages.computeIfAbsent(recipient.getUniqueId(), ignored -> new ConcurrentHashMap<>())
                    .put(pack.id, System.currentTimeMillis());
        }
        for (PackageCommand command : List.copyOf(pack.commands)) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command.command()
                    .replace("%player%", recipient.getName())
                    .replace("{player}", recipient.getName())
                    .replace("%uuid%", recipient.getUniqueId().toString()));
        }
        return Result.SUCCESS;
    }

    private static Material materialOr(String name) {
        Material material = name == null ? null : Material.matchMaterial(name);
        return material == null || !material.isItem() ? Material.CHEST : material;
    }

    record TagOffer(String tagId, boolean enabled, long price) {
    }

    record PackageCommand(long id, String command) {
    }

    @AllArgsConstructor(access = AccessLevel.PACKAGE)
    static final class Package {
        final String id;
        String displayName;
        Material icon;
        long price;
        boolean enabled;
        int sortOrder;
        /** Marks the buyer as owning the package once they hold it; empty for repeatable packages. */
        String ownedPermission;
        final List<PackageCommand> commands = new java.util.concurrent.CopyOnWriteArrayList<>();
    }

    /**
     * A rank for sale. {@link #id} is the LuckPerms group it grants; a higher {@link #tier}
     * outranks a lower one. A positive {@link #durationMillis} grants the group temporarily,
     * so LuckPerms removes it when the time runs out; {@code 0} grants it permanently.
     */
    @AllArgsConstructor(access = AccessLevel.PACKAGE)
    static final class Rank {
        final String id;
        String displayName;
        Material icon;
        long price;
        boolean enabled;
        int tier;
        long durationMillis;

        /** The time limit for menus, or the configured text for a permanent rank. */
        String durationText() {
            return durationMillis > 0 ? Durations.formatLong(durationMillis) : Lang.text("menus.credits-editor.duration-none");
        }
    }
}
