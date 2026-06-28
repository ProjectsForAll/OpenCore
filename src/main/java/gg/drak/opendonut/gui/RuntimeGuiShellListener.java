package gg.drak.opendonut.gui;

import gg.drak.opendonut.DonutSMPCore;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.InventoryHolder;
import skido.KKo0o0oOK;
import skido.oOo0o0KKoOK;
import skido.oOo0o0oOK;

/**
 * Post-processes legacy runtime shop and crate GUIs to use the shared border shell.
 */
public final class RuntimeGuiShellListener implements Listener {
   @EventHandler(priority = EventPriority.MONITOR)
   public void onInventoryOpen(InventoryOpenEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof KKo0o0oOK)) {
         return;
      }
      if (!(event.getPlayer() instanceof Player player)) {
         return;
      }

      DonutSMPCore plugin = DonutSMPCore.getInstance();
      DonutSMPCore.getInstance().getServer().getScheduler().runTask(plugin, () -> {
         if (!(player.getOpenInventory().getTopInventory().getHolder() instanceof KKo0o0oOK current)) {
            return;
         }
         if (current != holder) {
            return;
         }
         String liveTitle = player.getOpenInventory().getTitle();
         if (current instanceof oOo0o0oOK shop) {
            RuntimeGuiSupport.applyShopLayout(shop, liveTitle);
         } else if (current instanceof oOo0o0KKoOK crate) {
            RuntimeGuiSupport.applyCrateLayout(crate, liveTitle);
         }
      });
   }
}
