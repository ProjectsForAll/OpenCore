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
      CollectionsService service = CollectionsService.getInstance();
      long threshold = definition.getTierThreshold(tierIndex);
      long amount = service.getAmount(gui.getTargetUuid(), definition);
      boolean viewingSelf = player.getUniqueId().equals(gui.getTargetUuid());
      boolean completed = amount >= threshold;
      boolean claimed = completed && service.isClaimed(gui.getTargetUuid(), definition.id(), tierIndex);

      if (viewingSelf && completed && !claimed && service.getConfig().tierRewardsEnabled()) {
         CollectionsService.ClaimResult result = service.claimTierReward(player, definition.id(), tierIndex);
         switch (result) {
            case SUCCESS -> gui.open();
            case ALREADY_CLAIMED -> {
               player.sendMessage(LegacyColors.color("#AAAAAAThat reward was already claimed."));
               gui.open();
            }
            case KARMA_UNAVAILABLE -> player.sendMessage(LegacyColors.color(
               "#FF5555Karma rewards are unavailable right now."
            ));
            case DISABLED -> player.sendMessage(LegacyColors.color(
               "#FF5555Collection rewards are currently disabled."
            ));
            case LOCKED -> player.sendMessage(LegacyColors.color(
               "#FF5555You have not completed this level yet."
            ));
            default -> player.sendMessage(LegacyColors.color(
               "#FF5555Could not claim that reward. Try again."
            ));
         }
         return;
      }

      String statusText;
      String statusColor;
      if (!completed) {
         statusText = tierIndex == definition.getTier(amount) + 1 ? "Current Goal" : "Locked";
         statusColor = tierIndex == definition.getTier(amount) + 1 ? "#FFED6A" : "#FF5555";
      } else if (claimed) {
         statusText = "Claimed";
         statusColor = "#AAAAAA";
      } else {
         statusText = "Completed";
         statusColor = "#00FC88";
      }

      player.sendMessage(LegacyColors.color(
         "#38C1FC" + definition.displayName() + " Level " + tierIndex
            + " #AAAAAArequires #FFFFFF" + CollectionsFormat.formatAmount(threshold)
            + " #AAAAAA(" + statusColor + statusText + "#AAAAAA)"
      ));
   }
}
