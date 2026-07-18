package gg.drak.opendonut.collections;

import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public final class CollectionsGuiListener implements Listener {
   @EventHandler
   public void onInventoryClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }

      int rawSlot = event.getRawSlot();
      if (rawSlot < 0 || rawSlot >= event.getView().getTopInventory().getSize()) {
         return;
      }

      if (holder instanceof CollectionsMainGui mainGui) {
         event.setCancelled(true);
         this.handleMainGui(player, mainGui, rawSlot);
      } else if (holder instanceof CollectionsCategoryGui categoryGui) {
         event.setCancelled(true);
         this.handleCategoryGui(player, categoryGui, rawSlot);
      } else if (holder instanceof CollectionDetailGui detailGui) {
         event.setCancelled(true);
         this.handleDetailGui(player, detailGui, rawSlot);
      }
   }

   private void handleMainGui(Player player, CollectionsMainGui gui, int slot) {
      CollectionCategory category = gui.getCategoryAtSlot(slot);
      if (category == null) {
         return;
      }
      new CollectionsCategoryGui(player, category, gui.getTargetUuid(), gui.getTargetName()).open();
   }

   private void handleCategoryGui(Player player, CollectionsCategoryGui gui, int slot) {
      if (slot == gui.getBackSlot()) {
         new CollectionsMainGui(player, gui.getTargetUuid(), gui.getTargetName()).open();
         return;
      }

      String collectionId = gui.getCollectionAtSlot(slot);
      if (collectionId == null) {
         return;
      }

      CollectionDefinition definition = CollectionsService.getInstance().getConfig().getDefinition(collectionId);
      if (definition == null) {
         return;
      }

      new CollectionDetailGui(player, definition, gui.getTargetUuid(), gui.getTargetName()).open();
   }

   private void handleDetailGui(Player player, CollectionDetailGui gui, int slot) {
      if (slot == gui.getBackSlot()) {
         new CollectionsCategoryGui(player, gui.getDefinition().category(), gui.getTargetUuid(), gui.getTargetName()).open();
         return;
      }

      int tierIndex = gui.getTierAtSlot(slot);
      if (tierIndex <= 0) {
         return;
      }

      CollectionDefinition definition = gui.getDefinition();
      long threshold = definition.getTierThreshold(tierIndex);
      long amount = CollectionsService.getInstance().getAmount(gui.getTargetUuid(), definition);
      String statusText = amount >= threshold
         ? "Completed"
         : (tierIndex == definition.getTier(amount) + 1 ? "Current Goal" : "Locked");
      String statusColor = amount >= threshold
         ? "#00FC88"
         : (tierIndex == definition.getTier(amount) + 1 ? "#FFED6A" : "#FF5555");

      player.sendMessage(LegacyColors.color(
         "#38C1FC" + definition.displayName() + " Tier " + CollectionsFormat.toRoman(tierIndex)
            + " #AAAAAArequires #FFFFFF" + CollectionsFormat.formatAmount(threshold)
            + " #AAAAAA(" + statusColor + statusText + "#AAAAAA)"
      ));
   }
}
