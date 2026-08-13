package gg.drak.opendonut.shop;

import gg.drak.opendonut.editor.EditorDragDrop;
import gg.drak.opendonut.shop.virtual.ProductPickupCache;
import gg.drak.opendonut.shop.virtual.RotationScheduler;
import gg.drak.opendonut.shop.virtual.ShopEnums.PriceType;
import gg.drak.opendonut.shop.virtual.ShopEnums.ProductType;
import gg.drak.opendonut.shop.virtual.ShopEnums.RefreshType;
import gg.drak.opendonut.shop.virtual.ShopEnums.ShopCurrency;
import gg.drak.opendonut.shop.virtual.ShopRotation;
import gg.drak.opendonut.shop.virtual.VirtualProduct;
import gg.drak.opendonut.shop.virtual.VirtualShop;
import gg.drak.opendonut.shop.virtual.VirtualShopMenu;
import gg.drak.opendonut.shop.virtual.VirtualShopRegistry;
import gg.drak.opendonut.util.ChatPromptManager;
import gg.drak.opendonut.util.LegacyColors;
import java.io.IOException;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

public final class ShopEditorListener implements Listener {
   @EventHandler
   public void onInventoryClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getView().getTopInventory().getHolder();
      if (holder instanceof ShopDeleteConfirmGui confirm) {
         this.handleDeleteConfirm(event, confirm);
         return;
      }
      if (!(holder instanceof ShopEditorGui gui) || !(event.getWhoClicked() instanceof Player player)) {
         return;
      }
      int rawSlot = event.getRawSlot();
      boolean top = EditorDragDrop.isTopInventorySlot(event, rawSlot);
      switch (gui.getMode()) {
         case SHOP_LIST -> this.handleShopListClick(event, player, gui, rawSlot, top);
         case SHOP_OPTIONS -> this.handleShopOptionsClick(event, player, gui, rawSlot, top);
         case PRODUCT_OPTIONS -> this.handleProductOptionsClick(event, player, gui, rawSlot, top);
         case ROTATING_PRODUCTS -> this.handleRotatingProducts(event, player, gui, rawSlot, top);
         case ROTATION_LIST -> this.handleRotationList(event, player, gui, rawSlot, top);
         case ROTATION_OPTIONS -> this.handleRotationOptions(event, player, gui, rawSlot, top);
         case ROTATION_ITEMS -> this.handleRotationItems(event, player, gui, rawSlot, top);
         case LAYOUT_PICKER -> this.handleLayoutPicker(event, player, gui, rawSlot, top);
         case MENU_SLOTS -> this.handleMenuSlots(event, player, gui, rawSlot, top);
      }
   }

   @EventHandler
   public void onInventoryDrag(InventoryDragEvent event) {
      InventoryHolder holder = event.getView().getTopInventory().getHolder();
      if (holder instanceof ShopDeleteConfirmGui || holder instanceof ShopEditorGui) {
         event.setCancelled(true);
      }
   }

   private void handleDeleteConfirm(InventoryClickEvent event, ShopDeleteConfirmGui confirm) {
      event.setCancelled(true);
      if (!(event.getWhoClicked() instanceof Player player) || !EditorDragDrop.isTopInventorySlot(event, event.getRawSlot())) {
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
         ShopYamlStore.reloadRuntimeShop();
         player.sendMessage(LegacyColors.color("#FF5555Deleted shop #FFAA00" + confirm.getShopId() + "#FF5555."));
         ShopEditorGui.shopList(player, 0).openShopList();
      } catch (IllegalArgumentException | IOException exception) {
         player.sendMessage(LegacyColors.color("#FF5555Failed to delete shop: " + exception.getMessage()));
         ShopEditorGui.shopOptions(player, confirm.getShopId()).openShopOptions();
      }
   }

   private void handleShopListClick(InventoryClickEvent event, Player player, ShopEditorGui gui, int rawSlot, boolean top) {
      event.setCancelled(true);
      if (!top) {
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

   private void handleShopOptionsClick(InventoryClickEvent event, Player player, ShopEditorGui gui, int rawSlot, boolean top) {
      event.setCancelled(true);
      VirtualShop shop = VirtualShopRegistry.get().shop(gui.getShopId());
      if (shop == null) {
         return;
      }
      if (!top) {
         ItemStack clicked = event.getCurrentItem();
         if (clicked != null && !clicked.getType().isAir()) {
            shop.setIcon(clicked.getType());
            this.saveShop(player, shop);
            ShopEditorGui.shopOptions(player, shop.shopId()).openShopOptions();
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
         case ShopEditorGui.KEY_PRODUCTS -> ShopEditorGui.shopLayout(player, gui.getShopId());
         case ShopEditorGui.KEY_ROTATING -> ShopEditorGui.rotatingProducts(player, gui.getShopId(), 0).openRotatingProducts();
         case ShopEditorGui.KEY_ROTATIONS -> ShopEditorGui.rotationList(player, gui.getShopId(), 0).openRotationList();
         case ShopEditorGui.KEY_NAME -> this.prompt(player, "#FFAA00Enter a new name:", input -> {
            shop.setName(input);
            this.saveShop(player, shop);
            ShopEditorGui.shopOptions(player, shop.shopId()).openShopOptions();
         });
         case ShopEditorGui.KEY_DESCRIPTION -> this.prompt(player, "#FFAA00Enter description lines separated by |, or none to clear:", input -> {
            shop.setDescription(parseLines(input));
            this.saveShop(player, shop);
            ShopEditorGui.shopOptions(player, shop.shopId()).openShopOptions();
         });
         case ShopEditorGui.KEY_ALIASES -> this.prompt(player, "#FFAA00Enter aliases one per line using | (no slash). Type none to clear:", input -> {
            shop.aliases().clear();
            for (String alias : parseLines(input)) {
               shop.aliases().add(alias.replace("/", "").toLowerCase(Locale.ROOT));
            }
            this.saveShop(player, shop);
            player.sendMessage(LegacyColors.color("#55FF55Updated aliases. Commands were reloaded."));
            ShopEditorGui.shopOptions(player, shop.shopId()).openShopOptions();
         });
         case ShopEditorGui.KEY_SLOTS -> ShopEditorGui.menuSlots(player, shop.shopId()).openMenuSlots();
         case ShopEditorGui.KEY_PAGES -> this.prompt(player, "#FFAA00Enter pages amount (1-100):", input -> {
            try {
               shop.setPages(Integer.parseInt(input.trim()));
               this.saveShop(player, shop);
            } catch (NumberFormatException exception) {
               player.sendMessage(LegacyColors.color("#FF5555Invalid number."));
            }
            ShopEditorGui.shopOptions(player, shop.shopId()).openShopOptions();
         });
         case ShopEditorGui.KEY_PERMISSION -> {
            shop.setPermissionRequired(!shop.permissionRequired());
            this.saveShop(player, shop);
            ShopEditorGui.shopOptions(player, shop.shopId()).openShopOptions();
         }
         case ShopEditorGui.KEY_LAYOUTS -> ShopEditorGui.layoutPicker(player, shop.shopId()).openLayoutPicker();
         case ShopEditorGui.KEY_BUYING -> {
            shop.setBuying(!shop.buying());
            this.saveShop(player, shop);
            ShopEditorGui.shopOptions(player, shop.shopId()).openShopOptions();
         }
         case ShopEditorGui.KEY_SELLING -> {
            shop.setSelling(!shop.selling());
            this.saveShop(player, shop);
            ShopEditorGui.shopOptions(player, shop.shopId()).openShopOptions();
         }
         case ShopEditorGui.KEY_ICON -> player.sendMessage(LegacyColors.color("#FFAA00Click an item in your inventory to set the shop icon."));
         default -> {
         }
      }
   }

   private void handleProductOptionsClick(InventoryClickEvent event, Player player, ShopEditorGui gui, int rawSlot, boolean top) {
      event.setCancelled(true);
      VirtualShop shop = VirtualShopRegistry.get().shop(gui.getShopId());
      VirtualProduct product = shop == null ? null : shop.product(gui.getProductKey());
      if (product == null) {
         ShopEditorGui.shopLayout(player, gui.getShopId());
         return;
      }
      if (!top) {
         return;
      }
      String key = gui.getKeyAtSlot(rawSlot);
      ClickType click = event.getClick();
      if (ShopEditorGui.KEY_BACK.equals(key)) {
         if (product.rotating()) {
            ShopEditorGui.rotatingProducts(player, shop.shopId(), 0).openRotatingProducts();
         } else {
            ShopEditorGui.shopLayout(player, shop.shopId(), product.page());
         }
         return;
      }
      if (ShopEditorGui.KEY_DELETE.equals(key)) {
         if (click != ClickType.CONTROL_DROP) {
            player.sendMessage(LegacyColors.color("#FF5555Press Control + Q to delete this product."));
            return;
         }
         shop.removeProduct(product.key());
         this.saveShop(player, shop);
         player.sendMessage(LegacyColors.color("#FF5555Deleted product #FFAA00" + product.key() + "#FF5555."));
         ShopEditorGui.shopLayout(player, shop.shopId(), Math.max(1, product.page()));
         return;
      }
      if (ShopEditorGui.KEY_PRICE.equals(key)) {
         this.promptPrice(player, shop, product);
         return;
      }
      if (ShopEditorGui.KEY_TYPE.equals(key)) {
         if (product.type() == ProductType.COMMAND) {
            product.setType(ProductType.ITEM);
            product.setCommands(List.of());
            this.saveShop(player, shop);
            ShopEditorGui.productOptions(player, shop.shopId(), product.key()).openProductOptions();
         } else {
            this.prompt(player, "#FFAA00Enter commands one per line using | (%player% and %amount% supported):", input -> {
               product.setType(ProductType.COMMAND);
               product.setCommands(parseLines(input));
               this.saveShop(player, shop);
               ShopEditorGui.productOptions(player, shop.shopId(), product.key()).openProductOptions();
            });
         }
         return;
      }
      if (ShopEditorGui.KEY_COMMANDS.equals(key)) {
         if (product.type() == ProductType.COMMAND) {
            this.prompt(player, "#FFAA00Enter commands one per line using |, or none to clear:", input -> {
               product.setCommands(parseLines(input));
               this.saveShop(player, shop);
               ShopEditorGui.productOptions(player, shop.shopId(), product.key()).openProductOptions();
            });
         } else {
            product.setCompareNbt(!product.compareNbt());
            this.saveShop(player, shop);
            ShopEditorGui.productOptions(player, shop.shopId(), product.key()).openProductOptions();
         }
         return;
      }
      if (ShopEditorGui.KEY_STOCK.equals(key)) {
         this.prompt(player, "#FFAA00Enter stock as enabled|capacity|restockMin|restockMax|seconds (or none to disable):", input -> {
            if ("none".equalsIgnoreCase(input)) {
               product.stock().setEnabled(false);
            } else {
               String[] parts = input.split("\\|");
               product.stock().setEnabled(true);
               product.stock().setCapacity(parseInt(parts, 1, product.stock().capacity()));
               product.stock().setRestockMin(parseInt(parts, 2, 0));
               product.stock().setRestockMax(parseInt(parts, 3, 0));
               product.stock().setRestockSeconds(parseInt(parts, 4, 0));
               if (parts.length > 0) {
                  product.stock().setEnabled(!"false".equalsIgnoreCase(parts[0]) && !"0".equals(parts[0]));
               }
            }
            this.saveShop(player, shop);
            ShopEditorGui.productOptions(player, shop.shopId(), product.key()).openProductOptions();
         });
         return;
      }
      if (ShopEditorGui.KEY_LIMITS.equals(key)) {
         this.prompt(player, "#FFAA00Enter limits as enabled|buyLimit|sellLimit|resetSeconds (or none to disable):", input -> {
            if ("none".equalsIgnoreCase(input)) {
               product.limits().setEnabled(false);
            } else {
               String[] parts = input.split("\\|");
               product.limits().setEnabled(true);
               product.limits().setBuyLimit(parseInt(parts, 1, -1));
               product.limits().setSellLimit(parseInt(parts, 2, -1));
               product.limits().setResetSeconds(parseInt(parts, 3, 0));
            }
            this.saveShop(player, shop);
            ShopEditorGui.productOptions(player, shop.shopId(), product.key()).openProductOptions();
         });
         return;
      }
      if (ShopEditorGui.KEY_RANKS.equals(key)) {
         this.prompt(player, "#FFAA00Enter allowed ranks, then forbidden ranks as allowed|forbidden (comma lists, none to clear):", input -> {
            String[] parts = input.split("\\|", 2);
            replaceSet(product.allowedRanks(), parts.length > 0 ? parts[0] : "");
            replaceSet(product.forbiddenRanks(), parts.length > 1 ? parts[1] : "");
            this.saveShop(player, shop);
            ShopEditorGui.productOptions(player, shop.shopId(), product.key()).openProductOptions();
         });
         return;
      }
      if (ShopEditorGui.KEY_PERMS.equals(key)) {
         this.prompt(player, "#FFAA00Enter required perms, then forbidden perms as required|forbidden (comma lists, none to clear):", input -> {
            String[] parts = input.split("\\|", 2);
            replaceSet(product.requiredPermissions(), parts.length > 0 ? parts[0] : "");
            replaceSet(product.forbiddenPermissions(), parts.length > 1 ? parts[1] : "");
            this.saveShop(player, shop);
            ShopEditorGui.productOptions(player, shop.shopId(), product.key()).openProductOptions();
         });
         return;
      }
      if (ShopEditorGui.KEY_ITEM.equals(key)) {
         ItemStack cursor = EditorDragDrop.cursorItem(event);
         if (cursor != null) {
            event.setCursor(null);
            product.setItem(cursor.clone());
            this.saveShop(player, shop);
            ShopEditorGui.productOptions(player, shop.shopId(), product.key()).openProductOptions();
            return;
         }
         if (event.isRightClick()) {
            event.setCursor(product.createGiveItem());
         }
      }
   }

   private void handleRotatingProducts(InventoryClickEvent event, Player player, ShopEditorGui gui, int rawSlot, boolean top) {
      event.setCancelled(true);
      VirtualShop shop = VirtualShopRegistry.get().shop(gui.getShopId());
      if (shop == null) {
         return;
      }
      if (!top) {
         ItemStack clicked = event.getCurrentItem();
         if (clicked != null && !clicked.getType().isAir() && (event.getClick() == ClickType.SHIFT_LEFT || event.getClick() == ClickType.SHIFT_RIGHT || event.isLeftClick())) {
            this.addRotatingProduct(player, shop, clicked.clone());
         }
         return;
      }
      String key = gui.getKeyAtSlot(rawSlot);
      if (ShopEditorGui.KEY_BACK.equals(key)) {
         ShopEditorGui.shopOptions(player, shop.shopId()).openShopOptions();
         return;
      }
      if (ShopEditorGui.KEY_PAGE_PREV.equals(key)) {
         ShopEditorGui.rotatingProducts(player, shop.shopId(), gui.getPage() - 1).openRotatingProducts();
         return;
      }
      if (ShopEditorGui.KEY_PAGE_NEXT.equals(key)) {
         ShopEditorGui.rotatingProducts(player, shop.shopId(), gui.getPage() + 1).openRotatingProducts();
         return;
      }
      if (ShopEditorGui.KEY_CREATE.equals(key)) {
         ItemStack cursor = EditorDragDrop.cursorItem(event);
         if (cursor != null) {
            event.setCursor(null);
            this.addRotatingProduct(player, shop, cursor.clone());
         } else {
            player.sendMessage(LegacyColors.color("#FFAA00Drag an item onto this button to create a rotating product."));
         }
         return;
      }
      if (key != null && gui.isListSlot(rawSlot)) {
         ShopEditorGui.productOptions(player, shop.shopId(), key).openProductOptions();
      }
   }

   private void handleRotationList(InventoryClickEvent event, Player player, ShopEditorGui gui, int rawSlot, boolean top) {
      event.setCancelled(true);
      if (!top) {
         return;
      }
      VirtualShop shop = VirtualShopRegistry.get().shop(gui.getShopId());
      if (shop == null) {
         return;
      }
      String key = gui.getKeyAtSlot(rawSlot);
      if (ShopEditorGui.KEY_BACK.equals(key)) {
         ShopEditorGui.shopOptions(player, shop.shopId()).openShopOptions();
         return;
      }
      if (ShopEditorGui.KEY_ROTATION_NEW.equals(key)) {
         this.prompt(player, "#FFAA00Enter a rotation id (letters, numbers, underscore):", input -> {
            String id = ShopYamlStore.normalizeShopId(input);
            if (id == null) {
               player.sendMessage(LegacyColors.color("#FF5555Invalid id."));
            } else if (shop.rotation(id) != null) {
               player.sendMessage(LegacyColors.color("#FF5555Rotation already exists."));
            } else {
               ShopRotation rotation = new ShopRotation();
               rotation.setId(id);
               shop.rotations().put(id, rotation);
               this.saveShop(player, shop);
            }
            ShopEditorGui.rotationList(player, shop.shopId(), 0).openRotationList();
         });
         return;
      }
      if (key != null && gui.isListSlot(rawSlot)) {
         ShopEditorGui.rotationOptions(player, shop.shopId(), key).openRotationOptions();
      }
   }

   private void handleRotationOptions(InventoryClickEvent event, Player player, ShopEditorGui gui, int rawSlot, boolean top) {
      event.setCancelled(true);
      VirtualShop shop = VirtualShopRegistry.get().shop(gui.getShopId());
      ShopRotation rotation = shop == null ? null : shop.rotation(gui.getRotationId());
      if (rotation == null) {
         return;
      }
      if (!top) {
         ItemStack clicked = event.getCurrentItem();
         if (clicked != null && !clicked.getType().isAir()) {
            rotation.setIcon(clicked.getType());
            this.saveShop(player, shop);
            ShopEditorGui.rotationOptions(player, shop.shopId(), rotation.id()).openRotationOptions();
         }
         return;
      }
      String key = gui.getKeyAtSlot(rawSlot);
      if (ShopEditorGui.KEY_BACK.equals(key)) {
         ShopEditorGui.rotationList(player, shop.shopId(), 0).openRotationList();
         return;
      }
      if (ShopEditorGui.KEY_DELETE.equals(key)) {
         shop.rotations().remove(rotation.id());
         this.saveShop(player, shop);
         ShopEditorGui.rotationList(player, shop.shopId(), 0).openRotationList();
         return;
      }
      if (ShopEditorGui.KEY_ROTATION_RESET.equals(key)) {
         RotationScheduler.get().rotateNow(shop, rotation);
         player.sendMessage(LegacyColors.color("#55FF55Rotation refreshed."));
         ShopEditorGui.rotationOptions(player, shop.shopId(), rotation.id()).openRotationOptions();
         return;
      }
      if (ShopEditorGui.KEY_ROTATION_TYPE.equals(key)) {
         rotation.setRefreshType(rotation.refreshType() == RefreshType.INTERVAL ? RefreshType.FIXED : RefreshType.INTERVAL);
         this.saveShop(player, shop);
         ShopEditorGui.rotationOptions(player, shop.shopId(), rotation.id()).openRotationOptions();
         return;
      }
      if (ShopEditorGui.KEY_ROTATION_TIME.equals(key)) {
         if (rotation.refreshType() == RefreshType.INTERVAL) {
            this.prompt(player, "#FFAA00Enter interval in seconds:", input -> {
               try {
                  rotation.setIntervalSeconds(Integer.parseInt(input.trim()));
                  this.saveShop(player, shop);
               } catch (NumberFormatException exception) {
                  player.sendMessage(LegacyColors.color("#FF5555Invalid number."));
               }
               ShopEditorGui.rotationOptions(player, shop.shopId(), rotation.id()).openRotationOptions();
            });
         } else {
            this.prompt(player, "#FFAA00Enter fixed times as DAY=HH:MM,DAY=HH:MM:", input -> {
               rotation.fixedTimes().clear();
               for (String part : input.split(",")) {
                  String[] dayTime = part.split("=", 2);
                  if (dayTime.length != 2) {
                     continue;
                  }
                  try {
                     DayOfWeek day = DayOfWeek.valueOf(dayTime[0].trim().toUpperCase(Locale.ROOT));
                     rotation.fixedTimes().computeIfAbsent(day, ignored -> new ArrayList<>()).add(dayTime[1].trim());
                  } catch (IllegalArgumentException ignored) {
                  }
               }
               this.saveShop(player, shop);
               ShopEditorGui.rotationOptions(player, shop.shopId(), rotation.id()).openRotationOptions();
            });
         }
         return;
      }
      if (ShopEditorGui.KEY_ROTATION_SLOTS.equals(key)) {
         VirtualShopMenu.open(player, shop, 1, VirtualShopMenu.ViewMode.EDIT_ROTATION_SLOTS, rotation.id());
         return;
      }
      if (ShopEditorGui.KEY_ROTATION_ITEMS.equals(key)) {
         ShopEditorGui.rotationItems(player, shop.shopId(), rotation.id(), 0).openRotationItems();
      }
   }

   private void handleRotationItems(InventoryClickEvent event, Player player, ShopEditorGui gui, int rawSlot, boolean top) {
      event.setCancelled(true);
      if (!top) {
         return;
      }
      VirtualShop shop = VirtualShopRegistry.get().shop(gui.getShopId());
      ShopRotation rotation = shop == null ? null : shop.rotation(gui.getRotationId());
      if (rotation == null) {
         return;
      }
      String key = gui.getKeyAtSlot(rawSlot);
      if (ShopEditorGui.KEY_BACK.equals(key)) {
         ShopEditorGui.rotationOptions(player, shop.shopId(), rotation.id()).openRotationOptions();
         return;
      }
      if (key == null || !gui.isListSlot(rawSlot)) {
         return;
      }
      if (rotation.itemWeights().containsKey(key)) {
         rotation.itemWeights().remove(key);
      } else {
         rotation.itemWeights().put(key, 1.0D);
      }
      this.saveShop(player, shop);
      ShopEditorGui.rotationItems(player, shop.shopId(), rotation.id(), gui.getPage()).openRotationItems();
   }

   private void handleLayoutPicker(InventoryClickEvent event, Player player, ShopEditorGui gui, int rawSlot, boolean top) {
      event.setCancelled(true);
      if (!top) {
         return;
      }
      VirtualShop shop = VirtualShopRegistry.get().shop(gui.getShopId());
      if (shop == null) {
         return;
      }
      String key = gui.getKeyAtSlot(rawSlot);
      if (ShopEditorGui.KEY_BACK.equals(key)) {
         ShopEditorGui.shopOptions(player, shop.shopId()).openShopOptions();
         return;
      }
      if (ShopEditorGui.KEY_LAYOUT_MODE.equals(key)) {
         shop.setLayoutPaginated(!shop.layoutPaginated());
         this.saveShop(player, shop);
         ShopEditorGui.layoutPicker(player, shop.shopId()).openLayoutPicker();
         return;
      }
      if (key != null && gui.isListSlot(rawSlot)) {
         shop.layoutByPage().put(1, key);
         this.saveShop(player, shop);
         ShopEditorGui.layoutPicker(player, shop.shopId()).openLayoutPicker();
      }
   }

   private void handleMenuSlots(InventoryClickEvent event, Player player, ShopEditorGui gui, int rawSlot, boolean top) {
      event.setCancelled(true);
      if (!top || rawSlot < 0 || rawSlot > 26) {
         if (top) {
            ShopEditorGui.shopOptions(player, gui.getShopId()).openShopOptions();
         }
         return;
      }
      VirtualShop shop = VirtualShopRegistry.get().shop(gui.getShopId());
      if (shop == null) {
         return;
      }
      if (shop.menuSlots().contains(rawSlot)) {
         shop.menuSlots().remove((Integer) rawSlot);
      } else {
         shop.menuSlots().add(rawSlot);
      }
      this.saveShop(player, shop);
      ShopEditorGui.menuSlots(player, shop.shopId()).openMenuSlots();
   }

   private void promptPrice(Player player, VirtualShop shop, VirtualProduct product) {
      this.prompt(player, "#FFAA00Enter price as type|currency|buy|sell. Types: flat,float,dynamic,players. Currency: money,shards. Use -1 to disable. Click again after to cycle extra fields.", input -> {
         String[] parts = input.split("\\|");
         if (parts.length >= 1 && !parts[0].isBlank()) {
            product.pricing().setType(PriceType.from(parts[0]));
         }
         if (parts.length >= 2 && !parts[1].isBlank()) {
            product.setCurrency(ShopCurrency.from(parts[1]));
         }
         if (parts.length >= 3) {
            product.pricing().setBuy(parseDouble(parts[2], product.pricing().buy()));
            product.pricing().setBuyStart(product.pricing().buy());
            product.pricing().setBuyMin(product.pricing().buy());
            product.pricing().setPlayersStart(product.pricing().buy());
         }
         if (parts.length >= 4) {
            product.pricing().setSell(parseDouble(parts[3], product.pricing().sell()));
            product.pricing().setSellStart(product.pricing().sell());
            product.pricing().setSellMin(product.pricing().sell());
         }
         if (parts.length >= 6 && product.pricing().type() == PriceType.FLOAT) {
            product.pricing().setBuyMax(parseDouble(parts[4], product.pricing().buy()));
            product.pricing().setSellMax(parseDouble(parts[5], product.pricing().sell()));
         }
         if (parts.length >= 6 && product.pricing().type() == PriceType.DYNAMIC) {
            product.pricing().setBuyOffsetPercent(parseDouble(parts[4], 0));
            product.pricing().setSellOffsetPercent(parseDouble(parts[5], 0));
         }
         if (parts.length >= 5 && product.pricing().type() == PriceType.PLAYERS) {
            product.pricing().setPlayersOffsetPercent(parseDouble(parts[4], 0));
         }
         this.saveShop(player, shop);
         ShopEditorGui.productOptions(player, shop.shopId(), product.key()).openProductOptions();
      });
   }

   private void addRotatingProduct(Player player, VirtualShop shop, ItemStack item) {
      ProductPickupCache.PickedProduct picked = ProductPickupCache.take(item);
      VirtualProduct product = picked == null ? new VirtualProduct() : picked.product();
      if (picked == null) {
         product.setKey(ShopEditorGui.createFreshKey(shop, shop.rotatingProducts().size()));
         product.setItem(item);
         product.setCurrency(shop.defaultCurrency());
         product.pricing().setBuy(-1.0D);
         product.pricing().setSell(-1.0D);
      }
      product.setRotating(true);
      product.setSlot(-1);
      shop.putProduct(product);
      this.saveShop(player, shop);
      ShopEditorGui.rotatingProducts(player, shop.shopId(), 0).openRotatingProducts();
   }

   private void promptCreateShop(Player player, ShopEditorGui gui) {
      this.prompt(player, "#FFAA00Enter an internal name for a new shop. Letters, numbers, and underscore only:", input -> {
         try {
            String shopId = ShopYamlStore.createShop(input);
            ShopYamlStore.reloadRuntimeShop();
            player.sendMessage(LegacyColors.color("#55FF55Created shop #FFAA00" + shopId + "#55FF55."));
         } catch (IllegalArgumentException exception) {
            if ("exists".equals(exception.getMessage())) {
               player.sendMessage(LegacyColors.color("#FF5555Shop with such name already exists!"));
            } else {
               player.sendMessage(LegacyColors.color("#FF5555Only latin letters and numbers are allowed!"));
            }
         } catch (IOException exception) {
            player.sendMessage(LegacyColors.color("#FF5555Failed to create shop: " + exception.getMessage()));
         }
         ShopEditorGui.shopList(player, gui.getPage()).openShopList();
      });
   }

   private void prompt(Player player, String message, java.util.function.Consumer<String> callback) {
      ChatPromptManager.getInstance().cancel(player);
      player.closeInventory();
      ChatPromptManager.getInstance().prompt(player, message, callback);
   }

   private void saveShop(Player player, VirtualShop shop) {
      try {
         persistCategory(shop);
         VirtualShopRegistry.get().save(shop);
         player.sendMessage(LegacyColors.color("#55FF55Saved."));
      } catch (IOException exception) {
         player.sendMessage(LegacyColors.color("#FF5555Failed to save: " + exception.getMessage()));
      }
   }

   private static void persistCategory(VirtualShop shop) throws IOException {
      int slot = shop.menuSlots().isEmpty() ? gg.drak.opendonut.shop.virtual.VirtualShopStore.findNextMenuSlot() : shop.menuSlots().get(0);
      gg.drak.opendonut.shop.virtual.VirtualShopStore.upsertCategory(
         shop.categoryId(),
         shop.shopId(),
         shop.icon().name(),
         slot,
         shop.name(),
         shop.description()
      );
   }

   private static List<String> parseLines(String input) {
      if (input == null || input.isBlank() || "none".equalsIgnoreCase(input.trim())) {
         return List.of();
      }
      ArrayList<String> lines = new ArrayList<>();
      for (String part : input.split("\\|")) {
         String line = part.trim();
         if (!line.isEmpty()) {
            lines.add(line);
         }
      }
      return lines;
   }

   private static void replaceSet(Set<String> target, String csv) {
      target.clear();
      if (csv == null || csv.isBlank() || "none".equalsIgnoreCase(csv.trim())) {
         return;
      }
      for (String part : csv.split(",")) {
         String value = part.trim();
         if (!value.isEmpty()) {
            target.add(value);
         }
      }
   }

   private static int parseInt(String[] parts, int index, int fallback) {
      if (parts.length <= index) {
         return fallback;
      }
      try {
         return Integer.parseInt(parts[index].trim());
      } catch (NumberFormatException ignored) {
         return fallback;
      }
   }

   private static double parseDouble(String raw, double fallback) {
      try {
         return Double.parseDouble(raw.trim());
      } catch (NumberFormatException ignored) {
         return fallback;
      }
   }
}
