package gg.drak.opendonut.fixes;

import gg.drak.opendonut.gui.RuntimeGuiSupport;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import skido.o0o0Ko0K;

/**
 * Strips GUI-builder filler panes from the /sell inventory before sell-on-close runs,
 * so shell decoration is never sold or returned to the player.
 */
public final class SellGuiFillerGuardListener implements Listener {
   @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
   public void onInventoryClose(InventoryCloseEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof o0o0Ko0K)) {
         return;
      }

      Inventory inventory = event.getInventory();
      ItemStack[] contents = inventory.getContents();
      boolean changed = false;
      for (int slot = 0; slot < contents.length; slot++) {
         ItemStack item = contents[slot];
         if (RuntimeGuiSupport.isDecorativeFiller(item)) {
            contents[slot] = null;
            changed = true;
         }
      }
      if (changed) {
         inventory.setContents(contents);
      }
   }
}
