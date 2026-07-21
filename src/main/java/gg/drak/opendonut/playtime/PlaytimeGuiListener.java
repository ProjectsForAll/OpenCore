package gg.drak.opendonut.playtime;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public final class PlaytimeGuiListener implements Listener {
   @EventHandler
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof PlaytimeGui gui)) {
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

      switch (key) {
         case PlaytimeGui.KEY_BACK -> player.closeInventory();
         case PlaytimeGui.KEY_TOP -> PlaytimeLeaderboards.openTop(
            player,
            () -> new PlaytimeGui(player, gui.getTargetUuid(), gui.getTargetName()).open()
         );
         default -> {
         }
      }
   }
}
