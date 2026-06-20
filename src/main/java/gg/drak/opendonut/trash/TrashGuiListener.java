package gg.drak.opendonut.trash;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public final class TrashGuiListener implements Listener {
   @EventHandler
   public void onInventoryClose(InventoryCloseEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof TrashGui)) {
         return;
      }

      for (int slot = 0; slot < event.getInventory().getSize(); slot++) {
         ItemStack item = event.getInventory().getItem(slot);
         if (item != null && !item.getType().isAir()) {
            event.getInventory().setItem(slot, null);
         }
      }
   }
}
