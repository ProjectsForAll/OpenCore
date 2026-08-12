package gg.drak.opendonut.leaderboards.gui;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public final class LeaderboardsHubGuiListener implements Listener {
   @EventHandler
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof LeaderboardsHubGui hub)) {
         return;
      }
      if (!(event.getWhoClicked() instanceof Player)) {
         return;
      }

      int rawSlot = event.getRawSlot();
      if (rawSlot < 0 || rawSlot >= event.getView().getTopInventory().getSize()) {
         return;
      }

      event.setCancelled(true);
      String key = hub.getKeyAtSlot(rawSlot);
      if (key == null) {
         return;
      }
      if ("back".equals(key)) {
         hub.getPlayer().closeInventory();
         return;
      }

      ServerLeaderboardType type = hub.getTypeAtSlot(rawSlot);
      if (type != null) {
         hub.openBoard(type);
      }
   }
}
