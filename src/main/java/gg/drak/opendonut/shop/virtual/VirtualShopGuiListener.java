package gg.drak.opendonut.shop.virtual;

import gg.drak.opendonut.editor.EditorDragDrop;
import gg.drak.opendonut.shop.ShopEditorGui;
import gg.drak.opendonut.util.LegacyColors;
import java.io.IOException;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

public final class VirtualShopGuiListener implements Listener {
   @EventHandler
   public void onClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getView().getTopInventory().getHolder();
      if (!(event.getWhoClicked() instanceof Player player)) {
         return;
      }
      if (holder instanceof CentralShopMenu menu) {
         event.setCancelled(true);
         if (!EditorDragDrop.isTopInventorySlot(event, event.getRawSlot())) {
            return;
         }
         String shopId = menu.shopIdAt(event.getRawSlot());
         if (shopId != null) {
            VirtualShop shop = VirtualShopRegistry.get().shop(shopId);
            if (shop != null) {
               CentralShopMenu.openShop(player, shop, 1);
            }
         }
         return;
      }
      if (holder instanceof BuyAmountGui buy) {
         event.setCancelled(true);
         if (!EditorDragDrop.isTopInventorySlot(event, event.getRawSlot())) {
            return;
         }
         int slot = event.getRawSlot();
         if (slot == BuyAmountGui.SLOT_CANCEL) {
            VirtualShopMenu.open(player, buy.getShop(), buy.getPage(), VirtualShopMenu.ViewMode.NORMAL, null);
            return;
         }
         if (slot == BuyAmountGui.SLOT_MINUS_1) {
            buy.adjust(-1);
            return;
         }
         if (slot == BuyAmountGui.SLOT_MINUS_10) {
            buy.adjust(-10);
            return;
         }
         if (slot == BuyAmountGui.SLOT_PLUS_1) {
            buy.adjust(1);
            return;
         }
         if (slot == BuyAmountGui.SLOT_PLUS_10) {
            buy.adjust(10);
            return;
         }
         if (slot == BuyAmountGui.SLOT_CONFIRM) {
            VirtualProduct product = buy.getProduct();
            if (product != null) {
               ShopTransactionService.buy(player, buy.getShop(), product, buy.getAmount());
            }
            VirtualShopMenu.open(player, buy.getShop(), buy.getPage(), VirtualShopMenu.ViewMode.NORMAL, null);
         }
         return;
      }
      if (!(holder instanceof VirtualShopMenu menu)) {
         return;
      }
      this.handleShopMenuClick(event, player, menu);
   }

   @EventHandler
   public void onDrag(InventoryDragEvent event) {
      InventoryHolder holder = event.getView().getTopInventory().getHolder();
      if (holder instanceof CentralShopMenu || holder instanceof BuyAmountGui) {
         event.setCancelled(true);
         return;
      }
      if (!(holder instanceof VirtualShopMenu menu) || !(event.getWhoClicked() instanceof Player player)) {
         return;
      }
      if (menu.getViewMode() != VirtualShopMenu.ViewMode.EDIT_PRODUCTS) {
         event.setCancelled(true);
         return;
      }
      ItemStack cursor = event.getOldCursor();
      if (cursor == null || cursor.getType().isAir()) {
         event.setCancelled(true);
         return;
      }
      event.setCancelled(true);
      Integer slot = event.getRawSlots().stream().filter(raw -> raw < event.getView().getTopInventory().getSize()).findFirst().orElse(null);
      if (slot == null || !menu.isProductSlot(slot)) {
         return;
      }
      this.placeOnSlot(player, menu, slot, cursor.clone(), true);
   }

   private void handleShopMenuClick(InventoryClickEvent event, Player player, VirtualShopMenu menu) {
      int rawSlot = event.getRawSlot();
      boolean top = EditorDragDrop.isTopInventorySlot(event, rawSlot);
      if (rawSlot < 0) {
         event.setCancelled(true);
         menu.openBack();
         return;
      }
      if (menu.getViewMode() == VirtualShopMenu.ViewMode.NORMAL) {
         this.handleLiveClick(event, player, menu, rawSlot, top);
         return;
      }
      if (menu.getViewMode() == VirtualShopMenu.ViewMode.EDIT_ROTATION_SLOTS) {
         event.setCancelled(true);
         this.handleRotationSlots(player, menu, rawSlot, top);
         return;
      }
      this.handleEditProducts(event, player, menu, rawSlot, top);
   }

   private void handleLiveClick(InventoryClickEvent event, Player player, VirtualShopMenu menu, int rawSlot, boolean top) {
      if (top) {
         event.setCancelled(true);
         String key = menu.getKeyAtSlot(rawSlot);
         if (VirtualShopMenu.KEY_BACK.equals(key)) {
            menu.openBack();
            return;
         }
         if (VirtualShopMenu.KEY_PREV.equals(key)) {
            VirtualShopMenu.open(player, menu.getShop(), menu.getPage() - 1, menu.getViewMode(), null);
            return;
         }
         if (VirtualShopMenu.KEY_NEXT.equals(key)) {
            VirtualShopMenu.open(player, menu.getShop(), menu.getPage() + 1, menu.getViewMode(), null);
            return;
         }
         if (VirtualShopMenu.KEY_SELL_ALL.equals(key)) {
            ShopTransactionService.sellAll(player, menu.getShop());
            VirtualShopMenu.open(player, menu.getShop(), menu.getPage(), menu.getViewMode(), null);
            return;
         }
         if (!menu.isProductSlot(rawSlot)) {
            return;
         }
         VirtualProduct product = menu.getShop().productAt(menu.getPage(), rawSlot);
         if (product == null) {
            product = RotationScheduler.get().rotatingProductAt(menu.getShop(), menu.getPage(), rawSlot);
         }
         if (product == null) {
            return;
         }
         if (event.isRightClick()) {
            if (!menu.getShop().selling() || !product.pricing().canSell()) {
               player.sendMessage(LegacyColors.color("#FF5555This product cannot be sold."));
               return;
            }
            ShopTransactionService.sell(player, menu.getShop(), product, ShopTransactionService.countMatching(player, product));
            VirtualShopMenu.open(player, menu.getShop(), menu.getPage(), menu.getViewMode(), null);
            return;
         }
         if (!event.isLeftClick()) {
            return;
         }
         if (!product.pricing().canBuy()) {
            player.sendMessage(LegacyColors.color("#FF5555This product cannot be bought."));
            return;
         }
         new BuyAmountGui(player, menu.getShop(), product, menu.getPage()).open();
         return;
      }
      if (event.getClickedInventory() instanceof PlayerInventory && (event.getClick() == ClickType.SHIFT_LEFT || event.getClick() == ClickType.SHIFT_RIGHT)) {
         event.setCancelled(true);
         ItemStack item = event.getCurrentItem();
         if (item == null || item.getType().isAir() || !menu.getShop().selling()) {
            return;
         }
         for (VirtualProduct product : menu.getShop().normalProducts()) {
            if (ShopTransactionService.matches(product, item) && product.pricing().canSell()) {
               ShopTransactionService.sell(player, menu.getShop(), product, item.getAmount());
               VirtualShopMenu.open(player, menu.getShop(), menu.getPage(), menu.getViewMode(), null);
               return;
            }
         }
      }
   }

   private void handleRotationSlots(Player player, VirtualShopMenu menu, int rawSlot, boolean top) {
      if (!top) {
         return;
      }
      String key = menu.getKeyAtSlot(rawSlot);
      if (VirtualShopMenu.KEY_BACK.equals(key)) {
         menu.openBack();
         return;
      }
      if (VirtualShopMenu.KEY_PREV.equals(key)) {
         VirtualShopMenu.open(player, menu.getShop(), menu.getPage() - 1, menu.getViewMode(), menu.getRotationId());
         return;
      }
      if (VirtualShopMenu.KEY_NEXT.equals(key)) {
         VirtualShopMenu.open(player, menu.getShop(), menu.getPage() + 1, menu.getViewMode(), menu.getRotationId());
         return;
      }
      if (!menu.isProductSlot(rawSlot)) {
         return;
      }
      ShopRotation rotation = menu.getShop().rotation(menu.getRotationId());
      if (rotation == null) {
         return;
      }
      for (ShopRotation other : menu.getShop().rotations().values()) {
         if (other != rotation && other.slotsForPage(menu.getPage()).contains(rawSlot)) {
            return;
         }
      }
      java.util.List<Integer> slots = rotation.slotsForPage(menu.getPage());
      if (slots.contains(rawSlot)) {
         slots.remove((Integer) rawSlot);
      } else {
         slots.add(rawSlot);
      }
      this.save(player, menu.getShop());
      VirtualShopMenu.open(player, menu.getShop(), menu.getPage(), menu.getViewMode(), menu.getRotationId());
   }

   private void handleEditProducts(InventoryClickEvent event, Player player, VirtualShopMenu menu, int rawSlot, boolean top) {
      String key = menu.getKeyAtSlot(rawSlot);
      if (top && VirtualShopMenu.KEY_BACK.equals(key)) {
         event.setCancelled(true);
         menu.openBack();
         return;
      }
      if (top && VirtualShopMenu.KEY_PREV.equals(key)) {
         event.setCancelled(true);
         VirtualShopMenu.open(player, menu.getShop(), menu.getPage() - 1, menu.getViewMode(), null);
         return;
      }
      if (top && VirtualShopMenu.KEY_NEXT.equals(key)) {
         event.setCancelled(true);
         VirtualShopMenu.open(player, menu.getShop(), menu.getPage() + 1, menu.getViewMode(), null);
         return;
      }
      if (event.getClickedInventory() instanceof PlayerInventory) {
         if (event.getClick() == ClickType.SHIFT_LEFT || event.getClick() == ClickType.SHIFT_RIGHT) {
            event.setCancelled(true);
            ItemStack item = event.getCurrentItem();
            if (item == null || item.getType().isAir()) {
               return;
            }
            int target = this.firstFree(menu);
            if (target >= 0) {
               this.placeOnSlot(player, menu, target, item.clone(), false);
            }
         }
         return;
      }
      if (!top || !menu.isProductSlot(rawSlot)) {
         event.setCancelled(true);
         return;
      }

      ItemStack cursor = EditorDragDrop.cursorItem(event);
      VirtualProduct existing = menu.getShop().productAt(menu.getPage(), rawSlot);

      if (cursor != null && (event.getClick() == ClickType.LEFT || EditorDragDrop.isSwapFromPlayer(event, rawSlot))) {
         event.setCancelled(true);
         ItemStack copy = cursor.clone();
         event.setCursor(null);
         ItemStack swapped = existing == null ? null : ProductPickupCache.tag(VirtualShopMenu.editorProductItem(existing), menu.getShop().shopId(), existing);
         this.placeOnSlot(player, menu, rawSlot, copy, false);
         if (swapped != null) {
            player.setItemOnCursor(swapped);
         }
         return;
      }

      if (existing != null && event.getClick() == ClickType.LEFT) {
         event.setCancelled(true);
         ShopEditorGui.productOptions(player, menu.getShop().shopId(), existing.key()).openProductOptions();
         return;
      }

      if (existing != null && (event.getClick() == ClickType.RIGHT || event.getClick() == ClickType.SHIFT_RIGHT)) {
         event.setCancelled(true);
         ItemStack picked = ProductPickupCache.tag(VirtualShopMenu.editorProductItem(existing), menu.getShop().shopId(), existing);
         menu.getShop().removeProduct(existing.key());
         this.save(player, menu.getShop());
         menu.refreshInPlace();
         player.setItemOnCursor(picked);
         return;
      }
      event.setCancelled(true);
   }

   private void placeOnSlot(Player player, VirtualShopMenu menu, int slot, ItemStack item, boolean fromDrag) {
      ProductPickupCache.PickedProduct picked = ProductPickupCache.take(item);
      VirtualShop shop = menu.getShop();
      VirtualProduct occupying = shop.productAt(menu.getPage(), slot);
      if (occupying != null) {
         shop.removeProduct(occupying.key());
      }
      VirtualProduct product;
      if (picked != null) {
         product = picked.product();
         product.setRotating(false);
         product.setPage(menu.getPage());
         product.setSlot(slot);
         if (shop.product(product.key()) != null && shop.product(product.key()) != occupying) {
            product.setKey(ShopEditorGui.createFreshKey(shop, slot));
         }
      } else {
         product = new VirtualProduct();
         product.setKey(ShopEditorGui.createFreshKey(shop, slot));
         product.setItem(item);
         product.setPage(menu.getPage());
         product.setSlot(slot);
         product.setRotating(false);
         product.setCurrency(shop.defaultCurrency());
         product.pricing().setBuy(-1.0D);
         product.pricing().setSell(-1.0D);
      }
      shop.putProduct(product);
      this.save(player, shop);
      menu.refreshInPlace();
      if (!fromDrag) {
         player.setItemOnCursor(null);
      }
   }

   private int firstFree(VirtualShopMenu menu) {
      for (int slot = 0; slot < VirtualShop.PRODUCT_SLOTS; slot++) {
         if (menu.getShop().productAt(menu.getPage(), slot) == null) {
            return slot;
         }
      }
      return -1;
   }

   private void save(Player player, VirtualShop shop) {
      try {
         VirtualShopRegistry.get().save(shop);
      } catch (IOException exception) {
         player.sendMessage(LegacyColors.color("#FF5555Failed to save shop: " + exception.getMessage()));
      }
   }
}
