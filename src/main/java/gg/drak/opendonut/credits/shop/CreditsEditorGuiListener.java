package gg.drak.opendonut.credits.shop;

import gg.drak.opendonut.credits.CreditsMessages;
import gg.drak.opendonut.util.ChatPromptManager;
import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;

public final class CreditsEditorGuiListener implements Listener {
   @EventHandler
   public void onInventoryClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof CreditsEditorGui gui)) {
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
      ClickType click = event.getClick();

      switch (gui.getMode()) {
         case MAIN -> this.handleMain(player, key);
         case TAG_LIST -> this.handleTagList(player, gui, key, click);
         case TAG_PRICE -> this.handleTagPrice(player, gui, key);
         case CUSTOM_LIST -> this.handleCustomList(player, gui, key);
         case CUSTOM_DETAIL -> this.handleCustomDetail(player, gui, key, click);
         case COMMAND_DELETE_PROMPT -> this.handleDeletePrompt(player, gui, key);
         case COMMAND_DELETE_CONFIRM -> this.handleDeleteConfirm(player, gui, key);
      }
   }

   private void handleMain(Player player, String key) {
      if ("__tag_list__".equals(key)) {
         CreditsEditorGui.tagList(player, 0).open();
      } else if ("__custom_list__".equals(key)) {
         CreditsEditorGui.customList(player, 0).open();
      }
   }

   private void handleTagList(Player player, CreditsEditorGui gui, String key, ClickType click) {
      if ("__back_main__".equals(key)) {
         CreditsEditorGui.main(player).open();
         return;
      }
      if ("__tag_page__prev".equals(key)) {
         CreditsEditorGui.tagList(player, gui.getPage() - 1).open();
         return;
      }
      if ("__tag_page__next".equals(key)) {
         CreditsEditorGui.tagList(player, gui.getPage() + 1).open();
         return;
      }
      if (key == null) {
         return;
      }

      CreditsShopManager shop = CreditsShopManager.getInstance();
      if (click.isShiftClick() && click.isRightClick()) {
         shop.setTagEnabled(key, true);
         player.sendMessage(CreditsMessages.get("editor-tag-enabled", "#00FC88Tag enabled for sale."));
         CreditsEditorGui.tagList(player, gui.getPage()).open();
         return;
      }
      if (click.isShiftClick() && click.isLeftClick()) {
         shop.setTagEnabled(key, false);
         player.sendMessage(CreditsMessages.get("editor-tag-disabled", "#FF5555Tag disabled for sale."));
         CreditsEditorGui.tagList(player, gui.getPage()).open();
         return;
      }
      if (click.isLeftClick()) {
         CreditsEditorGui.tagPrice(player, key).open();
      }
   }

   private void handleTagPrice(Player player, CreditsEditorGui gui, String key) {
      if ("__back_tag_list__".equals(key)) {
         CreditsEditorGui.tagList(player, 0).open();
         return;
      }
      if (key == null) {
         return;
      }

      CreditsShopManager shop = CreditsShopManager.getInstance();
      if (key.startsWith("__price:")) {
         long delta = Long.parseLong(key.substring("__price:".length()));
         CreditsShopRepository.TagShopEntry entry = shop.getTagEntry(gui.getTagId());
         long current = entry == null ? 0L : entry.price();
         shop.setTagPrice(gui.getTagId(), Math.max(0L, current + delta));
         CreditsEditorGui.tagPrice(player, gui.getTagId()).open();
         return;
      }
      if ("__price_chat__".equals(key)) {
         ChatPromptManager.getInstance().prompt(
            player,
            "#FFED6AEnter the tag price for #ffed6a" + gui.getTagId() + "#FFED6A:",
            input -> {
               try {
                  long value = Long.parseLong(input.trim());
                  if (value < 0L) {
                     player.sendMessage(CreditsMessages.get("invalid-amount", "#FF5555Invalid amount."));
                     return;
                  }
                  shop.setTagPrice(gui.getTagId(), value);
                  CreditsEditorGui.tagPrice(player, gui.getTagId()).open();
               } catch (NumberFormatException exception) {
                  player.sendMessage(CreditsMessages.get("invalid-amount", "#FF5555Invalid amount."));
               }
            }
         );
         player.closeInventory();
      }
   }

   private void handleCustomList(Player player, CreditsEditorGui gui, String key) {
      if ("__back_main__".equals(key)) {
         CreditsEditorGui.main(player).open();
         return;
      }
      if ("__custom_page__prev".equals(key)) {
         CreditsEditorGui.customList(player, gui.getPage() - 1).open();
         return;
      }
      if ("__custom_page__next".equals(key)) {
         CreditsEditorGui.customList(player, gui.getPage() + 1).open();
         return;
      }
      if ("__create_package__".equals(key)) {
         ChatPromptManager.getInstance().prompt(
            player,
            "#FFED6AEnter a package id (lowercase, a-z 0-9 - _):",
            input -> {
               String packageId = CreditsShopManager.normalizePackageId(input.trim());
               if (!packageId.matches("[a-z0-9_-]+")) {
                  player.sendMessage(LegacyColors.color("#FF5555Invalid package id."));
                  return;
               }
               if (!CreditsShopManager.getInstance().createPackage(packageId, input.trim())) {
                  player.sendMessage(LegacyColors.color("#FF5555Failed to create package (maybe it already exists)."));
                  return;
               }
               CreditsEditorGui.customDetail(player, packageId).open();
            }
         );
         player.closeInventory();
         return;
      }
      if (key != null) {
         CreditsEditorGui.customDetail(player, key).open();
      }
   }

   private void handleCustomDetail(Player player, CreditsEditorGui gui, String key, ClickType click) {
      if ("__back_custom_list__".equals(key)) {
         CreditsEditorGui.customList(player, 0).open();
         return;
      }
      if ("__toggle_package__".equals(key)) {
         CreditsShopManager shop = CreditsShopManager.getInstance();
         CreditsShopRepository.PackageEntry entry = shop.getPackage(gui.getPackageId());
         if (entry != null) {
            shop.setPackageEnabled(gui.getPackageId(), !entry.enabled());
         }
         CreditsEditorGui.customDetail(player, gui.getPackageId()).open();
         return;
      }
      if ("__add_command__".equals(key)) {
         ChatPromptManager.getInstance().prompt(
            player,
            "#FFED6AEnter a command for package #ffed6a" + gui.getPackageId() + "#FFED6A (%player% supported):",
            input -> {
               if (input.isBlank()) {
                  player.sendMessage(LegacyColors.color("#FF5555Command cannot be empty."));
                  return;
               }
               CreditsShopManager.getInstance().addCommand(gui.getPackageId(), input.trim());
               CreditsEditorGui.customDetail(player, gui.getPackageId()).open();
            }
         );
         player.closeInventory();
         return;
      }

      if (key != null && key.startsWith("__price:")) {
         long delta = Long.parseLong(key.substring("__price:".length()));
         CreditsShopManager shop = CreditsShopManager.getInstance();
         CreditsShopRepository.PackageEntry entry = shop.getPackage(gui.getPackageId());
         long current = entry == null ? 0L : entry.price();
         shop.setPackagePrice(gui.getPackageId(), Math.max(0L, current + delta));
         CreditsEditorGui.customDetail(player, gui.getPackageId()).open();
         return;
      }
      if ("__price_chat__".equals(key)) {
         ChatPromptManager.getInstance().prompt(
            player,
            "#FFED6AEnter the package price for #ffed6a" + gui.getPackageId() + "#FFED6A:",
            input -> {
               try {
                  long value = Long.parseLong(input.trim());
                  if (value < 0L) {
                     player.sendMessage(CreditsMessages.get("invalid-amount", "#FF5555Invalid amount."));
                     return;
                  }
                  CreditsShopManager.getInstance().setPackagePrice(gui.getPackageId(), value);
                  CreditsEditorGui.customDetail(player, gui.getPackageId()).open();
               } catch (NumberFormatException exception) {
                  player.sendMessage(CreditsMessages.get("invalid-amount", "#FF5555Invalid amount."));
               }
            }
         );
         player.closeInventory();
         return;
      }

      if (key != null && key.startsWith("cmd:")) {
         int commandId = Integer.parseInt(key.substring("cmd:".length()));
         if (click.isShiftClick() && click.isLeftClick()) {
            CreditsShopManager.getInstance().swapCommandPriority(gui.getPackageId(), commandId, true);
            CreditsEditorGui.customDetail(player, gui.getPackageId()).open();
            return;
         }
         if (click.isShiftClick() && click.isRightClick()) {
            CreditsShopManager.getInstance().swapCommandPriority(gui.getPackageId(), commandId, false);
            CreditsEditorGui.customDetail(player, gui.getPackageId()).open();
            return;
         }
         if (click.isLeftClick()) {
            CreditsEditorGui.deletePrompt(player, gui.getPackageId(), commandId).open();
         }
      }
   }

   private void handleDeletePrompt(Player player, CreditsEditorGui gui, String key) {
      if ("__delete_no__".equals(key)) {
         CreditsEditorGui.customDetail(player, gui.getPackageId()).open();
         return;
      }
      if ("__delete_yes__".equals(key)) {
         CreditsEditorGui.deleteConfirm(player, gui.getPackageId(), gui.getCommandId()).open();
      }
   }

   private void handleDeleteConfirm(Player player, CreditsEditorGui gui, String key) {
      if ("__confirm_cancel__".equals(key)) {
         CreditsEditorGui.customDetail(player, gui.getPackageId()).open();
         return;
      }
      if ("__confirm_delete__".equals(key)) {
         CreditsShopManager.getInstance().deleteCommand(gui.getCommandId(), gui.getPackageId());
         player.sendMessage(CreditsMessages.get("editor-command-deleted", "#00FC88Command deleted."));
         CreditsEditorGui.customDetail(player, gui.getPackageId()).open();
      }
   }
}
