package gg.drak.opencore.sharded;

import gg.drak.opencore.util.Compat;
import gg.drak.opencore.OpenCore;
import org.bukkit.Material;
import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Rewrites sharded items and custom-enchanted tools made by older versions so they match
 * the current ones: the sharded id, item name and lore, healplate charges, bore and woodchopper uses and the
 * custom enchant data and lines. Charges, uses, levels, enchants, custom names and
 * durability carry over.
 *
 * <p>Items are updated in the player's inventory and ender chest on join, in block and
 * entity containers when opened, and when picked up. Plugin menus are left alone, since
 * their items are display copies.
 */
public final class ItemUpdater implements Listener {

    /** The up-to-date version of {@code item}, or null when it is already current. */
    public static ItemStack update(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return null;
        }
        ShardedItem sharded = ShardedItem.of(item);
        // Other plugins' items are never touched, not even round-tripped through their meta.
        if (sharded == null && !ToolEnchants.hasData(item)) {
            return null;
        }
        ItemStack copy = item.clone();
        if (sharded != null) {
            ItemStack fresh = sharded.create(ShardedItem.level(copy));
            Compat.editMeta(copy, meta -> {
                meta.getPersistentDataContainer().set(ShardedItem.KEY, PersistentDataType.STRING, sharded.id());
                Compat.itemName(meta, Compat.itemName(fresh.getItemMeta()));
                if (sharded.getMaterial() == Material.ENCHANTED_BOOK) {
                    meta.setLore(fresh.getItemMeta().getLore());
                }
            });
            if (sharded.isHealplate()) {
                Healplates.setCharges(copy, Healplates.charges(copy));
            } else if (sharded.hasUses()) {
                int uses = LimitedTools.uses(copy);
                if (uses <= 0) {
                    // Already spent more than the configured maximum allows.
                    return ShardedItemsModule.strip(copy);
                }
                LimitedTools.setUses(copy, uses);
            }
        }
        ToolEnchants.refresh(copy);
        return copy.equals(item) ? null : copy;
    }

    /** Updates every slot of {@code inventory} in place. */
    public static void updateAll(Inventory inventory) {
        ItemStack[] contents = inventory.getContents();
        for (int slot = 0; slot < contents.length; slot++) {
            try {
                ItemStack updated = update(contents[slot]);
                if (updated != null) {
                    inventory.setItem(slot, updated);
                }
            } catch (Throwable throwable) {
                OpenCore.getInstance().logSevere("Could not update the item in slot " + slot, throwable);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        updateAll(player.getInventory());
        updateAll(player.getEnderChest());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onOpen(InventoryOpenEvent event) {
        InventoryHolder holder = Compat.holder(event.getInventory());
        if (holder instanceof Container || holder instanceof DoubleChest || holder instanceof Entity) {
            updateAll(event.getInventory());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        Item drop = event.getItem();
        ItemStack updated = update(drop.getItemStack());
        if (updated != null) {
            drop.setItemStack(updated);
        }
    }
}
