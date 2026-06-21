package gg.drak.opendonut.repair;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;

final class RepairService {
   private RepairService() {
   }

   static boolean repairItem(ItemStack item) {
      if (item == null || item.getType().isAir()) {
         return false;
      }

      ItemMeta meta = item.getItemMeta();
      if (!(meta instanceof Damageable damageable)) {
         return false;
      }
      if (damageable.getDamage() <= 0) {
         return false;
      }

      damageable.setDamage(0);
      item.setItemMeta(meta);
      return true;
   }

   static int repairAll(Player player) {
      int repaired = 0;
      for (ItemStack item : player.getInventory().getContents()) {
         if (repairItem(item)) {
            repaired++;
         }
      }
      for (ItemStack item : player.getInventory().getArmorContents()) {
         if (repairItem(item)) {
            repaired++;
         }
      }
      if (repairItem(player.getInventory().getItemInOffHand())) {
         repaired++;
      }
      return repaired;
   }
}
