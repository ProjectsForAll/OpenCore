package gg.drak.opendonut.leaderboards.gui;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public final class LeaderboardGuiListener implements Listener {
   @EventHandler
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(event.getWhoClicked() instanceof Player)) {
         return;
      }
      if (!(holder instanceof AsyncHeadLeaderboardGui gui)) {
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
         case AsyncHeadLeaderboardGui.KEY_BACK -> {
            if (gui.getBackAction() != null) {
               gui.getBackAction().run();
            } else {
               event.getWhoClicked().closeInventory();
            }
         }
         case AsyncHeadLeaderboardGui.KEY_PREV -> gui.openPage(gui.getPage() - 1);
         case AsyncHeadLeaderboardGui.KEY_NEXT -> gui.openPage(gui.getPage() + 1);
         default -> {
         }
      }
   }
}
