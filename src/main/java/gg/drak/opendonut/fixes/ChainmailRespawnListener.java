package gg.drak.opendonut.fixes;

import com.destroystokyo.paper.event.player.PlayerPostRespawnEvent;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import skido.KKo0o0K;

/**
 * Ensures the chainmail-on-respawn kit includes armor, stone sword, and 16 steak.
 * The NMS hook and Bukkit fallback in the jar only guarantee armor in some code paths.
 */
public final class ChainmailRespawnListener implements Listener {
   private static final int CHAINMAIL_ON_RESPAWN_SLOT = 14;

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onPostRespawn(PlayerPostRespawnEvent event) {
      Player player = event.getPlayer();
      if (!KKo0o0K.getInstance().isEnabled(player, CHAINMAIL_ON_RESPAWN_SLOT)) {
         return;
      }

      giveKitIfMissing(player);
   }

   private static void giveKitIfMissing(Player player) {
      PlayerInventory inventory = player.getInventory();

      if (isEmpty(inventory.getHelmet())) {
         inventory.setHelmet(new ItemStack(Material.CHAINMAIL_HELMET));
      }
      if (isEmpty(inventory.getChestplate())) {
         inventory.setChestplate(new ItemStack(Material.CHAINMAIL_CHESTPLATE));
      }
      if (isEmpty(inventory.getLeggings())) {
         inventory.setLeggings(new ItemStack(Material.CHAINMAIL_LEGGINGS));
      }
      if (isEmpty(inventory.getBoots())) {
         inventory.setBoots(new ItemStack(Material.CHAINMAIL_BOOTS));
      }

      if (!hasPlainItem(inventory, Material.STONE_SWORD)) {
         addToFirstEmptyHotbarSlot(inventory, new ItemStack(Material.STONE_SWORD, 1));
      }
      if (!hasPlainItem(inventory, Material.COOKED_BEEF)) {
         addToFirstEmptyHotbarSlot(inventory, new ItemStack(Material.COOKED_BEEF, 16));
      }
   }

   private static boolean isEmpty(ItemStack item) {
      return item == null || item.getType().isAir();
   }

   private static boolean hasPlainItem(PlayerInventory inventory, Material material) {
      for (int slot = 0; slot < 9; slot++) {
         ItemStack item = inventory.getItem(slot);
         if (item != null && item.getType() == material && !item.hasItemMeta()) {
            return true;
         }
      }
      return false;
   }

   private static void addToFirstEmptyHotbarSlot(PlayerInventory inventory, ItemStack stack) {
      for (int slot = 0; slot < 9; slot++) {
         ItemStack existing = inventory.getItem(slot);
         if (existing == null || existing.getType().isAir()) {
            inventory.setItem(slot, stack);
            return;
         }
      }
      inventory.addItem(stack);
   }
}
