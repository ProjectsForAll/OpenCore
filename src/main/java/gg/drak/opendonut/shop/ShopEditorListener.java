package gg.drak.opendonut.shop;

import gg.drak.opendonut.util.LegacyColors;
import gg.drak.opendonut.editor.EditorDragDrop;
import gg.drak.opendonut.editor.EditorMenus;
import gg.drak.opendonut.util.ChatPromptManager;
import java.io.IOException;
import java.util.List;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import skido.KoOKKo0K;

public final class ShopEditorListener implements Listener {
   @EventHandler
   public void onInventoryClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof ShopEditorGui gui)) {
         return;
      }

      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }

      int rawSlot = event.getRawSlot();
      boolean topInventory = EditorDragDrop.isTopInventorySlot(event, rawSlot);

      if (gui.getMode() == ShopEditorGui.Mode.SHOP_LIST) {
         event.setCancelled(true);
         if (!topInventory) {
            return;
         }
         if (rawSlot == EditorMenus.RETURN_SLOT) {
            player.closeInventory();
            return;
         }
         String shopId = gui.getShopAtListSlot(rawSlot);
         if (shopId != null) {
            ChatPromptManager.getInstance().cancel(player);
            ShopEditorGui.shopLayout(player, shopId).openShopLayout();
         }
         return;
      }

      if (gui.getMode() == ShopEditorGui.Mode.PRODUCT_OPTIONS) {
         event.setCancelled(true);
         if (!topInventory) {
            return;
         }
         this.handleProductOptionsClick(player, gui, rawSlot, event.getClick());
         return;
      }

      if (gui.getMode() != ShopEditorGui.Mode.SHOP_LAYOUT) {
         return;
      }

      if (topInventory && (rawSlot == EditorMenus.RETURN_SLOT || rawSlot == EditorMenus.HELP_SLOT || rawSlot == EditorMenus.CREATE_SLOT)) {
         event.setCancelled(true);
         if (rawSlot == EditorMenus.RETURN_SLOT) {
            ChatPromptManager.getInstance().cancel(player);
            new ShopEditorGui(player).openShopList();
         } else if (rawSlot == EditorMenus.CREATE_SLOT) {
            player.sendMessage(LegacyColors.color("#FFED6A&lDrag an item into a shop slot to add it."));
         }
         return;
      }

      if (event.getClickedInventory() instanceof PlayerInventory) {
         if (event.getClick() == ClickType.SHIFT_LEFT || event.getClick() == ClickType.SHIFT_RIGHT) {
            event.setCancelled(true);
            ItemStack item = event.getCurrentItem();
            if (item == null || item.getType().isAir()) {
               return;
            }
            int target = gui.getEditableSlots().stream().filter(slot -> gui.getInventory().getItem(slot) == null
               || gui.getInventory().getItem(slot).getType().name().contains("STAINED_GLASS_PANE")).findFirst()
               .orElse(gui.getEditableSlots().stream().min(Integer::compareTo).orElse(-1));
            if (target >= 0) {
               this.promptCreateProduct(player, gui, target, item.clone());
               item.setAmount(item.getAmount() - 1);
            }
         }
         return;
      }

      if (!topInventory || !gui.getEditableSlots().contains(rawSlot)) {
         event.setCancelled(true);
         return;
      }

      ShopYamlStore.ShopItemEntry existing = ShopYamlStore.getItemBySlot(gui.getShopId(), rawSlot);
      ItemStack cursor = EditorDragDrop.cursorItem(event);

      if (cursor != null && (event.getClick() == ClickType.LEFT || EditorDragDrop.isSwapFromPlayer(event, rawSlot))) {
         ItemStack copy = cursor.clone();
         event.setCancelled(true);
         event.setCursor(null);
         this.promptCreateProduct(player, gui, rawSlot, copy);
         return;
      }

      if (existing != null && (event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT)) {
         event.setCancelled(true);
         ShopEditorGui.productOptions(player, gui.getShopId(), rawSlot).openProductOptions();
         return;
      }

      if (existing == null && cursor == null) {
         event.setCancelled(true);
         return;
      }

      event.setCancelled(true);
   }

   @EventHandler
   public void onInventoryDrag(InventoryDragEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof ShopEditorGui gui)) {
         return;
      }
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }
      if (gui.getMode() != ShopEditorGui.Mode.SHOP_LAYOUT) {
         event.setCancelled(true);
         return;
      }

      EditorDragDrop.handleDrag(event, gui.getEditableSlots(), slot -> {
         ItemStack placed = event.getView().getTopInventory().getItem(slot);
         if (placed != null && !placed.getType().isAir()) {
            this.promptCreateProduct(player, gui, slot, placed.clone());
         }
      });
   }

   private void promptCreateProduct(Player player, ShopEditorGui gui, int slot, ItemStack item) {
      ShopYamlStore.ShopItemEntry existing = ShopYamlStore.getItemBySlot(gui.getShopId(), slot);
      if (existing != null && existing.giveCommand() != null && !existing.giveCommand().isBlank()) {
         this.saveProduct(player, gui, slot, item, existing.price(), existing.giveCommand(), existing.key());
         return;
      }

      player.closeInventory();
      ChatPromptManager.getInstance().prompt(
         player,
         "#FFED6AEnter buy price for slot #ffed6a" + slot + "#FFED6A:",
         input -> {
            try {
               double price = Double.parseDouble(input);
               this.saveProduct(player, gui, slot, item, price, null, existing == null ? null : existing.key());
            } catch (NumberFormatException exception) {
               player.sendMessage(LegacyColors.color("#ff6a6aInvalid price."));
               ShopEditorGui.shopLayout(player, gui.getShopId()).openShopLayout();
            }
         }
      );
   }

   private void saveProduct(Player player, ShopEditorGui gui, int slot, ItemStack item, double price, String giveCommand, String existingKey) {
      try {
         String key = existingKey != null ? existingKey : ShopYamlStore.createItemKey(gui.getShopId(), slot);
         String displayName = null;
         if (item.hasItemMeta() && item.getItemMeta().hasDisplayName()) {
            displayName = item.getItemMeta().getDisplayName();
         }
         ShopYamlStore.ShopItemEntry entry = new ShopYamlStore.ShopItemEntry(
            key,
            item.getType().name(),
            slot,
            item.getAmount(),
            price,
            displayName,
            List.of("#FFFFFFBuy price: #55FF55%price%"),
            giveCommand
         );
         ShopYamlStore.saveItem(gui.getShopId(), entry);
         ShopYamlStore.reloadRuntimeShop();
         player.sendMessage(LegacyColors.color("#bbff6aSaved product #ffed6a" + key + "#bbff6a in slot #ffed6a" + slot + "#bbff6a."));
         ShopEditorGui.shopLayout(player, gui.getShopId()).openShopLayout();
      } catch (IOException exception) {
         player.sendMessage(LegacyColors.color("#ff6a6aFailed to save product: " + exception.getMessage()));
      }
   }

   private void handleProductOptionsClick(Player player, ShopEditorGui gui, int rawSlot, ClickType click) {
      ShopYamlStore.ShopItemEntry entry = ShopYamlStore.getItemBySlot(gui.getShopId(), gui.getProductSlot());
      if (entry == null) {
         ShopEditorGui.shopLayout(player, gui.getShopId()).openShopLayout();
         return;
      }

      if (rawSlot == EditorMenus.OPTIONS_RETURN_SLOT) {
         ShopEditorGui.shopLayout(player, gui.getShopId()).openShopLayout();
         return;
      }

      if (rawSlot == EditorMenus.OPTIONS_PRIMARY_SLOT) {
         player.closeInventory();
         ChatPromptManager.getInstance().prompt(
            player,
            "#FFED6AEnter new buy price for #ffed6a" + entry.key() + "#FFED6A:",
            input -> {
               try {
                  double price = Double.parseDouble(input);
                  this.saveUpdatedEntry(player, gui, entry.withPrice(price));
               } catch (NumberFormatException exception) {
                  player.sendMessage(LegacyColors.color("#ff6a6aInvalid price."));
                  ShopEditorGui.productOptions(player, gui.getShopId(), gui.getProductSlot()).openProductOptions();
               }
            }
         );
         return;
      }

      if (rawSlot == EditorMenus.OPTIONS_SECONDARY_SLOT) {
         player.closeInventory();
         ChatPromptManager.getInstance().prompt(
            player,
            "#FFED6AEnter give-command for #ffed6a" + entry.key() + "#FFED6A (%player% supported, 'none' to clear):",
            input -> {
               String command = "none".equalsIgnoreCase(input) ? null : input;
               this.saveUpdatedEntry(player, gui, entry.withGiveCommand(command));
            }
         );
         return;
      }

      if (rawSlot == EditorMenus.OPTIONS_DELETE_SLOT || click == ClickType.DROP || click == ClickType.CONTROL_DROP) {
         try {
            ShopYamlStore.removeItem(gui.getShopId(), entry.key());
            ShopYamlStore.reloadRuntimeShop();
            player.sendMessage(LegacyColors.color("#ff6a6aDeleted product #ffed6a" + entry.key() + "#ff6a6a."));
            ShopEditorGui.shopLayout(player, gui.getShopId()).openShopLayout();
         } catch (IOException exception) {
            player.sendMessage(LegacyColors.color("#ff6a6aFailed to delete product: " + exception.getMessage()));
         }
      }
   }

   private void saveUpdatedEntry(Player player, ShopEditorGui gui, ShopYamlStore.ShopItemEntry entry) {
      try {
         ShopYamlStore.saveItem(gui.getShopId(), entry);
         ShopYamlStore.reloadRuntimeShop();
         player.sendMessage(LegacyColors.color("#bbff6aUpdated product #ffed6a" + entry.key() + "#bbff6a."));
         ShopEditorGui.productOptions(player, gui.getShopId(), gui.getProductSlot()).openProductOptions();
      } catch (IOException exception) {
         player.sendMessage(LegacyColors.color("#ff6a6aFailed to save product: " + exception.getMessage()));
      }
   }
}
