package gg.drak.opendonut.credits.shop;

import gg.drak.opendonut.credits.CreditsManager;
import gg.drak.opendonut.credits.CreditsMessages;
import gg.drak.opendonut.tags.TagManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public final class CreditsShopGuiListener implements Listener {
   @EventHandler
   public void onInventoryClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof CreditsShopGui gui)) {
         return;
      }

      event.setCancelled(true);
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }

      int rawSlot = event.getRawSlot();
      if (rawSlot < 0 || rawSlot >= event.getView().getTopInventory().getSize()) {
         return;
      }

      String key = gui.getKeyAtSlot(rawSlot);
      if (key == null) {
         return;
      }

      switch (key) {
         case "__tags__" -> CreditsShopGui.tags(player, 0).open();
         case "__custom__" -> CreditsShopGui.custom(player, 0).open();
         case "__back_main__" -> CreditsShopGui.main(player).open();
         case "__page_prev__" -> this.changePage(player, gui, gui.getPage() - 1);
         case "__page_next__" -> this.changePage(player, gui, gui.getPage() + 1);
         default -> this.handlePurchase(player, gui, key);
      }
   }

   private void changePage(Player player, CreditsShopGui gui, int page) {
      if (page < 0) {
         return;
      }
      if (gui.getMode() == CreditsShopGui.Mode.TAGS) {
         CreditsShopGui.tags(player, page).open();
      } else if (gui.getMode() == CreditsShopGui.Mode.CUSTOM) {
         CreditsShopGui.custom(player, page).open();
      }
   }

   private void handlePurchase(Player player, CreditsShopGui gui, String key) {
      CreditsShopManager shop = CreditsShopManager.getInstance();
      CreditsShopManager.PurchaseResult result;
      String itemName;

      if (gui.getMode() == CreditsShopGui.Mode.TAGS) {
         result = shop.purchaseTag(player, key);
         TagManager tags = TagManager.getInstance();
         String display = tags.getDisplay(key);
         itemName = display == null ? key : display;
      } else if (gui.getMode() == CreditsShopGui.Mode.CUSTOM) {
         result = shop.purchasePackage(player, key);
         CreditsShopRepository.PackageEntry entry = shop.getPackage(key);
         itemName = entry == null ? key : entry.displayName();
      } else {
         return;
      }

      switch (result) {
         case SUCCESS -> player.sendMessage(CreditsMessages.replace(
            CreditsMessages.get("purchase-success", "#00FC88Purchased #FFD700%item% #00FC88for #FFD700%price% #00FC88credits."),
            "%item%", itemName
         ).replace("%price%", CreditsManager.getInstance().format(
            gui.getMode() == CreditsShopGui.Mode.TAGS
               ? shop.getTagEntry(key).price()
               : shop.getPackage(key).price()
         )));
         case ALREADY_OWNED -> player.sendMessage(CreditsMessages.get("purchase-owned", "#FF5555You already own that tag."));
         case INSUFFICIENT -> player.sendMessage(CreditsMessages.get("insufficient", "#FF5555You don't have enough credits."));
         case NOT_FOR_SALE -> player.sendMessage(CreditsMessages.get("purchase-unavailable", "#FF5555That item is not for sale."));
         case NOT_FOUND -> player.sendMessage(CreditsMessages.get("purchase-not-found", "#FF5555That item was not found."));
         case FAILED -> player.sendMessage(CreditsMessages.get("purchase-failed", "#FF5555Purchase failed."));
      }

      if (gui.getMode() == CreditsShopGui.Mode.TAGS) {
         CreditsShopGui.tags(player, gui.getPage()).open();
      } else if (gui.getMode() == CreditsShopGui.Mode.CUSTOM) {
         CreditsShopGui.custom(player, gui.getPage()).open();
      }
   }
}
