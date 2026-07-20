package gg.drak.opendonut.progression;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public final class ProgressionLeaderboardGuiListener implements Listener {
   @EventHandler
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }
      if (!(holder instanceof ProgressionLeaderboardHubGui gui)) {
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

      if ("back".equals(key)) {
         player.closeInventory();
         return;
      }
      if (ProgressionLeaderboardHubGui.KEY_STARS.equals(key)) {
         gui.openStarsBoard();
         return;
      }
      if (ProgressionLeaderboardHubGui.KEY_TOTAL_EXP.equals(key)) {
         gui.openTotalExpBoard();
         return;
      }

      ProgressionStatType type = gui.getTypeAtSlot(rawSlot);
      if (type != null) {
         gui.openStatBoard(type);
      }
   }
}
