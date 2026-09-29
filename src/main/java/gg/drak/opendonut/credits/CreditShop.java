package gg.drak.opendonut.credits;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.database.Database;
import gg.drak.opendonut.tags.TagModule;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * What {@code /creditshop} sells: existing chat tags that an admin put on sale, and
 * command packages (a price plus console commands run for the buyer).
 */
final class CreditShop {
    private final DonutSMPCore plugin;
    private final CreditsModule credits;
    private final TagModule tags;
    private final Map<String, TagOffer> tagOffers = new ConcurrentHashMap<>();
    private final Map<String, Package> packages = new ConcurrentHashMap<>();
    private String tagTable;
    private String packageTable;
    private String commandTable;

    CreditShop(DonutSMPCore plugin, CreditsModule credits, TagModule tags) {
        this.plugin = plugin;
        this.credits = credits;
        this.tags = tags;
    }

    void enable() {
        Database db = plugin.database();
        tagTable = db.table("credit_shop_tags");
        packageTable = db.table("credit_shop_packages");
        commandTable = db.table("credit_shop_commands");
        db.schema(
                "CREATE TABLE IF NOT EXISTS " + tagTable + " (tag_id VARCHAR(64) NOT NULL PRIMARY KEY, "
                        + "enabled INT NOT NULL DEFAULT 0, price BIGINT NOT NULL DEFAULT 0)",
                "CREATE TABLE IF NOT EXISTS " + packageTable + " (package_id VARCHAR(64) NOT NULL PRIMARY KEY, "
                        + "display_name TEXT NOT NULL, icon VARCHAR(64) NOT NULL, price BIGINT NOT NULL DEFAULT 0, "
                        + "enabled INT NOT NULL DEFAULT 0, sort_order INT NOT NULL DEFAULT 0)",
                "CREATE TABLE IF NOT EXISTS " + commandTable + " (" + db.autoIncrementKey("id") + ", "
                        + "package_id VARCHAR(64) NOT NULL, priority INT NOT NULL DEFAULT 0, command TEXT NOT NULL)");
        tagOffers.clear();
        packages.clear();
        db.query("SELECT tag_id, enabled, price FROM " + tagTable, row ->
                tagOffers.put(row.getString(1), new TagOffer(row.getString(1), row.getInt(2) != 0, row.getLong(3))));
        db.query("SELECT package_id, display_name, icon, price, enabled, sort_order FROM " + packageTable, row -> {
            Package pack = new Package(row.getString(1), row.getString(2),
                    materialOr(row.getString(3)), row.getLong(4), row.getInt(5) != 0, row.getInt(6));
            return packages.put(pack.id, pack);
        });
        db.query("SELECT id, package_id, command FROM " + commandTable + " ORDER BY priority, id", row -> {
            Package pack = packages.get(row.getString(2));
            if (pack != null) {
                pack.commands.add(new PackageCommand(row.getLong(1), row.getString(3)));
            }
            return null;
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
        plugin.database().run(() -> plugin.database().update(
                plugin.database().upsert(tagTable, new String[]{"tag_id"}, new String[]{"enabled", "price"}),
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
        Package pack = new Package(id, displayName, Material.CHEST, 0, false, packages.size());
        packages.put(id, pack);
        savePackage(pack);
        return true;
    }

    void savePackage(Package pack) {
        plugin.database().run(() -> plugin.database().update(
                plugin.database().upsert(packageTable, new String[]{"package_id"},
                        new String[]{"display_name", "icon", "price", "enabled", "sort_order"}),
                pack.id, pack.displayName, pack.icon.name(), pack.price, pack.enabled, pack.sortOrder));
    }

    void deletePackage(Package pack) {
        packages.remove(pack.id);
        plugin.database().run(() -> {
            plugin.database().update("DELETE FROM " + commandTable + " WHERE package_id = ?", pack.id);
            plugin.database().update("DELETE FROM " + packageTable + " WHERE package_id = ?", pack.id);
        });
    }

    CompletableFuture<Void> addCommand(Package pack, String command) {
        String stored = command.startsWith("/") ? command.substring(1) : command;
        int priority = pack.commands.size();
        return plugin.database().supply(() -> plugin.database().insert(
                "INSERT INTO " + commandTable + " (package_id, priority, command) VALUES (?, ?, ?)",
                pack.id, priority, stored)).thenAccept(id -> pack.commands.add(new PackageCommand(id, stored)));
    }

    void removeCommand(Package pack, PackageCommand command) {
        pack.commands.remove(command);
        plugin.database().run(() -> plugin.database().update("DELETE FROM " + commandTable + " WHERE id = ?", command.id()));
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
        plugin.database().run(() -> {
            for (int i = 0; i < order.size(); i++) {
                plugin.database().update("UPDATE " + commandTable + " SET priority = ? WHERE id = ?", i, order.get(i).id());
            }
        });
    }

    // ---- purchases ---------------------------------------------------------------------

    enum Result { SUCCESS, OWNED, INSUFFICIENT, UNAVAILABLE }

    Result buyTag(Player player, String tagId) {
        TagOffer offer = tagOffers.get(tagId);
        if (offer == null || !offer.enabled() || !tags.exists(tagId)) {
            return Result.UNAVAILABLE;
        }
        if (tags.canUse(player, tagId)) {
            return Result.OWNED;
        }
        if (!credits.store().withdraw(player.getUniqueId(), offer.price())) {
            return Result.INSUFFICIENT;
        }
        tags.grant(player.getUniqueId(), tagId);
        return Result.SUCCESS;
    }

    Result buyPackage(Player player, Package pack) {
        if (pack == null || !pack.enabled) {
            return Result.UNAVAILABLE;
        }
        if (!credits.store().withdraw(player.getUniqueId(), pack.price)) {
            return Result.INSUFFICIENT;
        }
        for (PackageCommand command : List.copyOf(pack.commands)) {
            Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command.command()
                    .replace("%player%", player.getName())
                    .replace("{player}", player.getName())
                    .replace("%uuid%", player.getUniqueId().toString()));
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

    static final class Package {
        final String id;
        String displayName;
        Material icon;
        long price;
        boolean enabled;
        int sortOrder;
        final List<PackageCommand> commands = new java.util.concurrent.CopyOnWriteArrayList<>();

        Package(String id, String displayName, Material icon, long price, boolean enabled, int sortOrder) {
            this.id = id;
            this.displayName = displayName;
            this.icon = icon;
            this.price = price;
            this.enabled = enabled;
            this.sortOrder = sortOrder;
        }
    }
}
