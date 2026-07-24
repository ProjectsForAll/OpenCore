package gg.drak.opendonut.gui;

import gg.drak.opendonut.DonutSMPCore;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.InventoryHolder;
import skido.KKo0o0oOK;

/**
 * Post-processes every legacy {@link KKo0o0oOK} GUI (stats, help, homes, shop, crates, …)
 * so they use the shared black-border / colored-corner / air-interior shell.
 */
public final class RuntimeGuiShellListener implements Listener {
   @EventHandler(priority = EventPriority.MONITOR)
   public void onInventoryOpen(InventoryOpenEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof KKo0o0oOK)) {
         return;
      }
      // Modern AbstractInventoryGui menus already build the shell themselves.
      if (holder instanceof AbstractInventoryGui) {
         return;
      }
      if (!(event.getPlayer() instanceof Player player)) {
         return;
      }

      DonutSMPCore plugin = DonutSMPCore.getInstance();
      plugin.getServer().getScheduler().runTask(plugin, () -> {
         if (!(player.getOpenInventory().getTopInventory().getHolder() instanceof KKo0o0oOK current)) {
            return;
         }
         if (current != holder) {
            return;
         }
         String liveTitle = player.getOpenInventory().getTitle();
         RuntimeGuiSupport.applyLegacyLayout(current, liveTitle);
      });
   }
}
