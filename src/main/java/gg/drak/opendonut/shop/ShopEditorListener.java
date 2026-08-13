package gg.drak.opendonut.shop;

import gg.drak.opendonut.editor.EditorDragDrop;
import gg.drak.opendonut.util.ChatPromptManager;
import gg.drak.opendonut.util.LegacyColors;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class ShopEditorListener implements Listener {
   @EventHandler
   public void onInventoryClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getView().getTopInventory().getHolder();
      if (holder instanceof ShopDeleteConfirmGui confirm) {
         this.handleDeleteConfirm(event, confirm);
         return;
      }
      if (!(holder instanceof ShopEditorGui gui)) {
         return;
      }
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }

      int rawSlot = event.getRawSlot();
      boolean topInventory = EditorDragDrop.isTopInventorySlot(event, rawSlot);

      switch (gui.getMode()) {
         case SHOP_LIST -> this.handleShopListClick(event, player, gui, rawSlot, topInventory);
         case SHOP_OPTIONS -> this.handleShopOptionsClick(event, player, gui, rawSlot, topInventory);
         case PRODUCT_OPTIONS -> this.handleProductOptionsClick(event, player, gui, rawSlot, topInventory);
         case SHOP_LAYOUT -> this.handleShopLayoutClick(event, player, gui, rawSlot, topInventory);
      }
   }

   @EventHandler
   public void onInventoryDrag(InventoryDragEvent event) {
      InventoryHolder holder = event.getView().getTopInventory().getHolder();
      if (holder instanceof ShopDeleteConfirmGui) {
         event.setCancelled(true);
         return;
      }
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

   private void handleDeleteConfirm(InventoryClickEvent event, ShopDeleteConfirmGui confirm) {
      event.setCancelled(true);
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }
      if (!EditorDragDrop.isTopInventorySlot(event, event.getRawSlot())) {
         return;
      }
      if (event.getRawSlot() == ShopDeleteConfirmGui.SLOT_CANCEL) {
         ShopEditorGui.shopOptions(player, confirm.getShopId()).openShopOptions();
         return;
      }
      if (event.getRawSlot() != ShopDeleteConfirmGui.SLOT_ACCEPT) {
         return;
      }
      try {
         ShopYamlStore.deleteShop(confirm.getShopId());
      } catch (IllegalArgumentException | IOException exception) {
         player.sendMessage(LegacyColors.color("#FF5555Failed to delete shop: " + exception.getMessage()));
         ShopEditorGui.shopOptions(player, confirm.getShopId()).openShopOptions();
         return;
      }
      try {
         ShopYamlStore.reloadRuntimeShop();
      } catch (RuntimeException exception) {
         player.sendMessage(LegacyColors.color(
            "#FFAA00Shop files were deleted, but /shop failed to reload: #FFFFFF"
               + exception.getMessage()
         ));
         player.sendMessage(LegacyColors.color("#AAAAAARun #FFAA00/donutsmpcore reload #AAAAAAif the old menu is still open."));
      }
      player.sendMessage(LegacyColors.color("#FF5555Deleted shop #FFAA00" + confirm.getShopId() + "#FF5555."));
      ShopEditorGui.shopList(player, 0).openShopList();
   }

   private void handleShopListClick(
      InventoryClickEvent event,
      Player player,
      ShopEditorGui gui,
      int rawSlot,
      boolean topInventory
   ) {
      event.setCancelled(true);
      if (!topInventory) {
         return;
      }
      String key = gui.getKeyAtSlot(rawSlot);
      if (ShopEditorGui.KEY_CREATE.equals(key)) {
         this.promptCreateShop(player, gui);
         return;
      }
      if (ShopEditorGui.KEY_PAGE_PREV.equals(key)) {
         ShopEditorGui.shopList(player, gui.getPage() - 1).openShopList();
         return;
      }
      if (ShopEditorGui.KEY_PAGE_NEXT.equals(key)) {
         ShopEditorGui.shopList(player, gui.getPage() + 1).openShopList();
         return;
      }
      if (key != null && gui.isListSlot(rawSlot)) {
         ChatPromptManager.getInstance().cancel(player);
         ShopEditorGui.shopOptions(player, key).openShopOptions();
      }
   }

   private void handleShopOptionsClick(
      InventoryClickEvent event,
      Player player,
      ShopEditorGui gui,
      int rawSlot,
      boolean topInventory
   ) {
      event.setCancelled(true);
      if (!topInventory) {
         ItemStack clicked = event.getCurrentItem();
         if (clicked != null && !clicked.getType().isAir()) {
            this.setShopIcon(player, gui, clicked);
         }
         return;
      }

      String key = gui.getKeyAtSlot(rawSlot);
      if (key == null) {
         return;
      }
      switch (key) {
         case ShopEditorGui.KEY_BACK -> ShopEditorGui.shopList(player, 0).openShopList();
         case ShopEditorGui.KEY_DELETE -> new ShopDeleteConfirmGui(player, gui.getShopId()).open();
         case ShopEditorGui.KEY_PRODUCTS -> ShopEditorGui.shopLayout(player, gui.getShopId()).openShopLayout();
         case ShopEditorGui.KEY_NAME -> this.promptShopName(player, gui);
         case ShopEditorGui.KEY_DESCRIPTION -> this.promptShopDescription(player, gui);
         case ShopEditorGui.KEY_SLOTS -> this.promptMenuSlot(player, gui);
         case ShopEditorGui.KEY_PAGES -> this.cycleShopSize(player, gui);
         case ShopEditorGui.KEY_ICON -> player.sendMessage(LegacyColors.color("#FFAA00Click an item in your inventory to set the shop icon."));
         default -> {
         }
      }
   }

   private void handleShopLayoutClick(
      InventoryClickEvent event,
      Player player,
      ShopEditorGui gui,
      int rawSlot,
      boolean topInventory
   ) {
      if (topInventory && ShopEditorGui.KEY_BACK.equals(gui.getKeyAtSlot(rawSlot))) {
         event.setCancelled(true);
         ChatPromptManager.getInstance().cancel(player);
         ShopEditorGui.shopOptions(player, gui.getShopId()).openShopOptions();
         return;
      }

      int backSlot = ShopYamlStore.getBackSlot(gui.getShopId());
      if (topInventory && rawSlot == backSlot) {
         event.setCancelled(true);
         ChatPromptManager.getInstance().cancel(player);
         ShopEditorGui.shopOptions(player, gui.getShopId()).openShopOptions();
         return;
      }

      if (event.getClickedInventory() instanceof PlayerInventory) {
         if (event.getClick() == ClickType.SHIFT_LEFT || event.getClick() == ClickType.SHIFT_RIGHT) {
            event.setCancelled(true);
            ItemStack item = event.getCurrentItem();
            if (item == null || item.getType().isAir()) {
               return;
            }
            int target = gui.getEditableSlots().stream()
               .filter(slot -> {
                  ItemStack current = gui.getInventory().getItem(slot);
                  return current == null || current.getType().isAir();
               })
               .min(Integer::compareTo)
               .orElse(-1);
            if (target >= 0) {
               this.promptCreateProduct(player, gui, target, item.clone());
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

      if (existing != null && event.getClick() == ClickType.LEFT) {
         event.setCancelled(true);
         ShopEditorGui.productOptions(player, gui.getShopId(), rawSlot).openProductOptions();
         return;
      }

      if (existing != null && (event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT)) {
         event.setCancelled(true);
         try {
            ShopYamlStore.removeItem(gui.getShopId(), existing.key());
            ShopYamlStore.reloadRuntimeShop();
            ItemStack picked = cursorItemFromEntry(existing);
            ShopEditorGui.shopLayout(player, gui.getShopId()).openShopLayout();
            player.setItemOnCursor(picked);
         } catch (IOException exception) {
            player.sendMessage(LegacyColors.color("#FF5555Failed to pick product: " + exception.getMessage()));
         }
         return;
      }

      event.setCancelled(true);
   }

   private void handleProductOptionsClick(
      InventoryClickEvent event,
      Player player,
      ShopEditorGui gui,
      int rawSlot,
      boolean topInventory
   ) {
      event.setCancelled(true);
      if (!topInventory) {
         return;
      }

      ShopYamlStore.ShopItemEntry entry = ShopYamlStore.getItemBySlot(gui.getShopId(), gui.getProductSlot());
      if (entry == null) {
         ShopEditorGui.shopLayout(player, gui.getShopId()).openShopLayout();
         return;
      }

      String key = gui.getKeyAtSlot(rawSlot);
      ClickType click = event.getClick();
      if (ShopEditorGui.KEY_BACK.equals(key)) {
         ShopEditorGui.shopLayout(player, gui.getShopId()).openShopLayout();
         return;
      }

      if (ShopEditorGui.KEY_DELETE.equals(key)) {
         if (click != ClickType.CONTROL_DROP) {
            player.sendMessage(LegacyColors.color("#FF5555Press Control + Q to delete this product."));
            return;
         }
         try {
            ShopYamlStore.removeItem(gui.getShopId(), entry.key());
            ShopYamlStore.reloadRuntimeShop();
            player.sendMessage(LegacyColors.color("#FF5555Deleted product #FFAA00" + entry.key() + "#FF5555."));
            ShopEditorGui.shopLayout(player, gui.getShopId()).openShopLayout();
         } catch (IOException exception) {
            player.sendMessage(LegacyColors.color("#FF5555Failed to delete product: " + exception.getMessage()));
         }
         return;
      }

      if (ShopEditorGui.KEY_PRICE.equals(key)) {
         this.promptPrice(player, gui, entry);
         return;
      }

      if (ShopEditorGui.KEY_COMMANDS.equals(key) && entry.giveCommand() != null) {
         this.promptGiveCommand(player, gui, entry);
         return;
      }

      if (ShopEditorGui.KEY_TYPE.equals(key)) {
         this.promptProductType(player, gui, entry);
         return;
      }

      if (ShopEditorGui.KEY_ITEM.equals(key)) {
         ItemStack cursor = EditorDragDrop.cursorItem(event);
         if (cursor != null) {
            ItemStack copy = cursor.clone();
            event.setCursor(null);
            this.saveProduct(player, gui, gui.getProductSlot(), copy, entry.price(), entry.giveCommand(), entry.key());
            return;
         }
         if (event.isRightClick()) {
            event.setCursor(cursorItemFromEntry(entry));
         }
      }
   }

   private void promptCreateShop(Player player, ShopEditorGui gui) {
      ChatPromptManager.getInstance().cancel(player);
      player.closeInventory();
      ChatPromptManager.getInstance().prompt(
         player,
         "#FFAA00Enter an internal name for a new shop. #AAAAAALetters, numbers, and underscore only:",
         input -> {
            try {
               String shopId = ShopYamlStore.createShop(input);
               ShopYamlStore.reloadRuntimeShop();
               player.sendMessage(LegacyColors.color("#55FF55Created shop #FFAA00" + shopId + "#55FF55."));
               ShopEditorGui.shopList(player, gui.getPage()).openShopList();
            } catch (IllegalArgumentException exception) {
               if ("exists".equals(exception.getMessage())) {
                  player.sendMessage(LegacyColors.color("#FF5555Shop with such name already exists!"));
               } else {
                  player.sendMessage(LegacyColors.color("#FF5555Only latin letters and numbers are allowed!"));
               }
               ShopEditorGui.shopList(player, gui.getPage()).openShopList();
            } catch (IOException exception) {
               player.sendMessage(LegacyColors.color("#FF5555Failed to create shop: " + exception.getMessage()));
               ShopEditorGui.shopList(player, gui.getPage()).openShopList();
            }
         }
      );
   }

   private void promptShopName(Player player, ShopEditorGui gui) {
      player.closeInventory();
      ChatPromptManager.getInstance().prompt(
         player,
         "#FFAA00Enter a new name for #FFFFFF" + gui.getShopId() + "#FFAA00:",
         input -> {
            try {
               ShopYamlStore.setCategoryName(gui.getShopId(), input);
               ShopYamlStore.reloadRuntimeShop();
               player.sendMessage(LegacyColors.color("#55FF55Updated shop name."));
            } catch (IOException exception) {
               player.sendMessage(LegacyColors.color("#FF5555Failed to save name: " + exception.getMessage()));
            }
            ShopEditorGui.shopOptions(player, gui.getShopId()).openShopOptions();
         }
      );
   }

   private void promptShopDescription(Player player, ShopEditorGui gui) {
      player.closeInventory();
      ChatPromptManager.getInstance().prompt(
         player,
         "#FFAA00Enter shop description lines separated by #FFFFFF|#FFAA00, or #FFFFFFnone #FFAA00to clear:",
         input -> {
            try {
               List<String> lore;
               if ("none".equalsIgnoreCase(input) || input.isBlank()) {
                  lore = List.of();
               } else {
                  String[] parts = input.split("\\|");
                  lore = new ArrayList<>();
                  for (String part : parts) {
                     String line = part.trim();
                     if (!line.isEmpty()) {
                        lore.add(line);
                     }
                  }
               }
               ShopYamlStore.setCategoryLore(gui.getShopId(), lore);
               ShopYamlStore.reloadRuntimeShop();
               player.sendMessage(LegacyColors.color("#55FF55Updated shop description."));
            } catch (IOException exception) {
               player.sendMessage(LegacyColors.color("#FF5555Failed to save description: " + exception.getMessage()));
            }
            ShopEditorGui.shopOptions(player, gui.getShopId()).openShopOptions();
         }
      );
   }

   private void promptMenuSlot(Player player, ShopEditorGui gui) {
      player.closeInventory();
      ChatPromptManager.getInstance().prompt(
         player,
         "#FFAA00Enter the main shop menu slot #AAAAAA(0-26)#FFAA00:",
         input -> {
            try {
               int slot = Integer.parseInt(input.trim());
               if (slot < 0 || slot > 26) {
                  player.sendMessage(LegacyColors.color("#FF5555Slot must be between 0 and 26."));
               } else {
                  ShopYamlStore.setCategorySlot(gui.getShopId(), slot);
                  ShopYamlStore.reloadRuntimeShop();
                  player.sendMessage(LegacyColors.color("#55FF55Updated menu slot."));
               }
            } catch (NumberFormatException exception) {
               player.sendMessage(LegacyColors.color("#FF5555Invalid slot."));
            } catch (IOException exception) {
               player.sendMessage(LegacyColors.color("#FF5555Failed to save slot: " + exception.getMessage()));
            }
            ShopEditorGui.shopOptions(player, gui.getShopId()).openShopOptions();
         }
      );
   }

   private void cycleShopSize(Player player, ShopEditorGui gui) {
      try {
         int next = ShopYamlStore.nextShopSize(ShopYamlStore.getShopSize(gui.getShopId()));
         ShopYamlStore.setShopSize(gui.getShopId(), next);
         ShopYamlStore.reloadRuntimeShop();
         player.sendMessage(LegacyColors.color("#55FF55Shop size set to #FFAA00" + next + "#55FF55."));
      } catch (IOException exception) {
         player.sendMessage(LegacyColors.color("#FF5555Failed to change size: " + exception.getMessage()));
      }
      ShopEditorGui.shopOptions(player, gui.getShopId()).openShopOptions();
   }

   private void setShopIcon(Player player, ShopEditorGui gui, ItemStack item) {
      try {
         ShopYamlStore.setCategoryMaterial(gui.getShopId(), item.getType().name());
         ShopYamlStore.reloadRuntimeShop();
         player.sendMessage(LegacyColors.color("#55FF55Updated shop icon."));
      } catch (IOException exception) {
         player.sendMessage(LegacyColors.color("#FF5555Failed to save icon: " + exception.getMessage()));
      }
      ShopEditorGui.shopOptions(player, gui.getShopId()).openShopOptions();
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
         "#FFAA00Enter buy price for slot #FFFFFF" + slot + "#FFAA00:",
         input -> {
            try {
               double price = Double.parseDouble(input);
               this.saveProduct(player, gui, slot, item, price, null, existing == null ? null : existing.key());
            } catch (NumberFormatException exception) {
               player.sendMessage(LegacyColors.color("#FF5555Invalid price."));
               ShopEditorGui.shopLayout(player, gui.getShopId()).openShopLayout();
            }
         }
      );
   }

   private void promptPrice(Player player, ShopEditorGui gui, ShopYamlStore.ShopItemEntry entry) {
      player.closeInventory();
      ChatPromptManager.getInstance().prompt(
         player,
         "#FFAA00Enter new buy price for #FFFFFF" + entry.key() + "#FFAA00:",
         input -> {
            try {
               double price = Double.parseDouble(input);
               this.saveUpdatedEntry(player, gui, entry.withPrice(price));
            } catch (NumberFormatException exception) {
               player.sendMessage(LegacyColors.color("#FF5555Invalid price."));
               ShopEditorGui.productOptions(player, gui.getShopId(), gui.getProductSlot()).openProductOptions();
            }
         }
      );
   }

   private void promptGiveCommand(Player player, ShopEditorGui gui, ShopYamlStore.ShopItemEntry entry) {
      player.closeInventory();
      ChatPromptManager.getInstance().prompt(
         player,
         "#FFAA00Enter give-command for #FFFFFF" + entry.key() + "#FFAA00 (%player% supported, 'none' to clear):",
         input -> {
            String command = "none".equalsIgnoreCase(input) ? null : input;
            this.saveUpdatedEntry(player, gui, entry.withGiveCommand(command));
         }
      );
   }

   private void promptProductType(Player player, ShopEditorGui gui, ShopYamlStore.ShopItemEntry entry) {
      if (entry.giveCommand() != null && !entry.giveCommand().isBlank()) {
         this.saveUpdatedEntry(player, gui, entry.withGiveCommand(null));
         player.sendMessage(LegacyColors.color("#55FF55Product type set to #FFAA00Item#55FF55."));
         return;
      }
      this.promptGiveCommand(player, gui, entry);
   }

   private void saveProduct(
      Player player,
      ShopEditorGui gui,
      int slot,
      ItemStack item,
      double price,
      String giveCommand,
      String existingKey
   ) {
      try {
         String key = existingKey != null ? existingKey : ShopYamlStore.createItemKey(gui.getShopId(), slot);
         ShopYamlStore.ShopItemEntry entry = ShopYamlStore.fromItemStack(key, slot, item, price, giveCommand);
         ShopYamlStore.saveItem(gui.getShopId(), entry);
         ShopYamlStore.reloadRuntimeShop();
         player.sendMessage(LegacyColors.color(
            "#55FF55Saved product #FFAA00" + key + "#55FF55 in slot #FFAA00" + slot + "#55FF55."
         ));
         if (gui.getMode() == ShopEditorGui.Mode.PRODUCT_OPTIONS) {
            ShopEditorGui.productOptions(player, gui.getShopId(), slot).openProductOptions();
         } else {
            ShopEditorGui.shopLayout(player, gui.getShopId()).openShopLayout();
         }
      } catch (IOException exception) {
         player.sendMessage(LegacyColors.color("#FF5555Failed to save product: " + exception.getMessage()));
      }
   }

   private void saveUpdatedEntry(Player player, ShopEditorGui gui, ShopYamlStore.ShopItemEntry entry) {
      try {
         ShopYamlStore.saveItem(gui.getShopId(), entry);
         ShopYamlStore.reloadRuntimeShop();
         player.sendMessage(LegacyColors.color("#55FF55Updated product #FFAA00" + entry.key() + "#55FF55."));
         ShopEditorGui.productOptions(player, gui.getShopId(), gui.getProductSlot()).openProductOptions();
      } catch (IOException exception) {
         player.sendMessage(LegacyColors.color("#FF5555Failed to save product: " + exception.getMessage()));
      }
   }

   private static ItemStack cursorItemFromEntry(ShopYamlStore.ShopItemEntry entry) {
      Material material = Material.matchMaterial(entry.material());
      ItemStack item = ShopItemMetadata.buildPurchaseTemplate(
         material == null ? Material.STONE : material,
         entry.displayName(),
         entry.lore(),
         entry.enchantments(),
         entry.effects()
      );
      item.setAmount(Math.max(1, Math.min(entry.amount(), item.getMaxStackSize())));
      return item;
   }
}
