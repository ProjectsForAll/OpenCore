package gg.drak.opendonut.staff;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.core.PlayerLifecycle;
import gg.drak.opendonut.util.ItemCodec;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * The last known inventory of each player, saved when they leave, so staff can view and
 * edit it while they are offline. An offline edit is stored as pending and replaces the
 * player's inventory when they next join.
 *
 * <p>Contents are 41 slots: 0-35 storage (0-8 hotbar), 36-39 armour (boots first), 40 off hand.
 */
public final class InventoryStore implements Module, PlayerLifecycle.PlayerData {
    public static final int SIZE = 41;

    private final DonutSMPCore plugin;
    private final Map<UUID, ItemStack[]> pendingEdits = new ConcurrentHashMap<>();
    private String table;

    public InventoryStore(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        table = plugin.database().table("inventories");
        plugin.database().schema("CREATE TABLE IF NOT EXISTS " + table + " (uuid VARCHAR(36) NOT NULL PRIMARY KEY, "
                + "contents LONGTEXT NOT NULL, pending INT NOT NULL DEFAULT 0, updated BIGINT NOT NULL)");
        plugin.lifecycle().register(this);
    }

    @Override
    public void load(UUID uuid, String name) {
        plugin.database().queryOne("SELECT contents FROM " + table + " WHERE uuid = ? AND pending = 1",
                row -> ItemCodec.decode(row.getString(1), SIZE), uuid).ifPresent(items -> pendingEdits.put(uuid, items));
    }

    @Override
    public void joined(Player player) {
        ItemStack[] edited = pendingEdits.remove(player.getUniqueId());
        if (edited != null) {
            apply(player.getInventory(), edited);
            save(player);
        }
    }

    @Override
    public void unload(Player player) {
        pendingEdits.remove(player.getUniqueId());
        save(player);
    }

    public static ItemStack[] capture(PlayerInventory inventory) {
        ItemStack[] out = new ItemStack[SIZE];
        ItemStack[] storage = inventory.getStorageContents();
        System.arraycopy(storage, 0, out, 0, Math.min(36, storage.length));
        ItemStack[] armor = inventory.getArmorContents();
        System.arraycopy(armor, 0, out, 36, Math.min(4, armor.length));
        out[40] = inventory.getItemInOffHand();
        for (int i = 0; i < out.length; i++) {
            out[i] = out[i] == null ? null : out[i].clone();
        }
        return out;
    }

    public static void apply(PlayerInventory inventory, ItemStack[] items) {
        ItemStack[] storage = new ItemStack[36];
        System.arraycopy(items, 0, storage, 0, 36);
        inventory.setStorageContents(storage);
        ItemStack[] armor = new ItemStack[4];
        System.arraycopy(items, 36, armor, 0, 4);
        inventory.setArmorContents(armor);
        inventory.setItemInOffHand(items[40]);
    }

    public void save(Player player) {
        UUID uuid = player.getUniqueId();
        String encoded = ItemCodec.encode(capture(player.getInventory()));
        long now = System.currentTimeMillis();
        plugin.database().run(() -> plugin.database().update(
                plugin.database().upsert(table, new String[]{"uuid"}, new String[]{"contents", "pending", "updated"}),
                uuid, encoded, 0, now));
    }

    /** The stored inventory of an offline player, or null when none was ever saved. Database thread. */
    public ItemStack[] read(UUID uuid) {
        return plugin.database().queryOne("SELECT contents FROM " + table + " WHERE uuid = ?",
                row -> ItemCodec.decode(row.getString(1), SIZE), uuid).orElse(null);
    }

    /** Saves an edit to an offline player's inventory, to be applied at their next join. */
    public void writePending(UUID uuid, ItemStack[] items) {
        String encoded = ItemCodec.encode(items);
        long now = System.currentTimeMillis();
        plugin.database().run(() -> plugin.database().update(
                plugin.database().upsert(table, new String[]{"uuid"}, new String[]{"contents", "pending", "updated"}),
                uuid, encoded, 1, now));
    }
}
