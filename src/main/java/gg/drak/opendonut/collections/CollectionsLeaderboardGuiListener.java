package gg.drak.opendonut.collections;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public final class CollectionsLeaderboardGuiListener implements Listener {
   @EventHandler
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }

      int rawSlot = event.getRawSlot();
      if (rawSlot < 0 || rawSlot >= event.getView().getTopInventory().getSize()) {
         return;
      }

      if (holder instanceof CollectionsLeaderboardHubGui hub) {
         event.setCancelled(true);
         String key = hub.getKeyAtSlot(rawSlot);
         if (key == null) {
            return;
         }
         if ("back".equals(key)) {
            player.closeInventory();
            return;
         }
         if (CollectionsLeaderboardHubGui.KEY_OVERALL.equals(key)) {
            hub.openOverallBoard();
            return;
         }
         CollectionCategory category = hub.getCategoryAtSlot(rawSlot);
         if (category != null) {
            hub.openCategoryBoard(category);
         }
         return;
      }

      if (holder instanceof CollectionsLeaderboardCategoryGui categoryGui) {
         event.setCancelled(true);
         String key = categoryGui.getKeyAtSlot(rawSlot);
         if (key == null) {
            return;
         }
         if ("back".equals(key)) {
            new CollectionsLeaderboardHubGui(player).open();
            return;
         }
         if (CollectionsLeaderboardCategoryGui.KEY_CATEGORY_TOTAL.equals(key)) {
            categoryGui.openCategoryTotalBoard();
            return;
         }
         String collectionId = categoryGui.getCollectionAtSlot(rawSlot);
         if (collectionId != null) {
            categoryGui.openCollectionBoard(collectionId);
         }
      }
   }
}
