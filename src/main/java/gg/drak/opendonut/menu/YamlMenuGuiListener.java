package gg.drak.opendonut.menu;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public final class YamlMenuGuiListener implements Listener {
   @EventHandler
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof YamlMenuGui gui)) {
         return;
      }
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }

      event.setCancelled(true);
      int rawSlot = event.getRawSlot();
      if (rawSlot < 0 || rawSlot >= event.getView().getTopInventory().getSize()) {
         return;
      }

      String key = gui.getKeyAtSlot(rawSlot);
      if (key == null) {
         return;
      }

      YamlMenuActions.handle(player, gui, gui.getItem(key));
   }
}
