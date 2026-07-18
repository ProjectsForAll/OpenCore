package gg.drak.opendonut.fixes;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

/**
 * When the global respawn kit feature is disabled, strip any plain chainmail kit
 * that legacy jar listeners may still grant.
 */
public final class RespawnKitStripListener implements Listener {
   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onPostRespawn(PlayerPostRespawnEvent event) {
      stripKit(event.getPlayer());
   }

   static void stripKit(Player player) {
      PlayerInventory inventory = player.getInventory();
      clearIfPlain(inventory, inventory.getHelmet(), Material.CHAINMAIL_HELMET, true);
      clearIfPlain(inventory, inventory.getChestplate(), Material.CHAINMAIL_CHESTPLATE, true);
      clearIfPlain(inventory, inventory.getLeggings(), Material.CHAINMAIL_LEGGINGS, true);
      clearIfPlain(inventory, inventory.getBoots(), Material.CHAINMAIL_BOOTS, true);

      for (int slot = 0; slot < inventory.getSize(); slot++) {
         ItemStack item = inventory.getItem(slot);
         if (item == null || item.hasItemMeta()) {
            continue;
         }
         Material type = item.getType();
         if (type == Material.STONE_SWORD || type == Material.COOKED_BEEF
            || type == Material.CHAINMAIL_HELMET || type == Material.CHAINMAIL_CHESTPLATE
            || type == Material.CHAINMAIL_LEGGINGS || type == Material.CHAINMAIL_BOOTS) {
            inventory.setItem(slot, null);
         }
      }
   }

   private static void clearIfPlain(PlayerInventory inventory, ItemStack item, Material material, boolean armor) {
      if (item != null && item.getType() == material && !item.hasItemMeta()) {
         if (armor) {
            if (material == Material.CHAINMAIL_HELMET) {
               inventory.setHelmet(null);
            } else if (material == Material.CHAINMAIL_CHESTPLATE) {
               inventory.setChestplate(null);
            } else if (material == Material.CHAINMAIL_LEGGINGS) {
               inventory.setLeggings(null);
            } else if (material == Material.CHAINMAIL_BOOTS) {
               inventory.setBoots(null);
            }
         }
      }
   }
}
