package gg.drak.opendonut.shop;

import gg.drak.opendonut.gui.CornerColor;
import gg.drak.opendonut.gui.EditorInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.shop.virtual.ProductPickupCache;
import gg.drak.opendonut.shop.virtual.ShopEnums.ProductType;
import gg.drak.opendonut.shop.virtual.ShopRotation;
import gg.drak.opendonut.shop.virtual.VirtualProduct;
import gg.drak.opendonut.shop.virtual.VirtualShop;
import gg.drak.opendonut.shop.virtual.VirtualShopMenu;
import gg.drak.opendonut.shop.virtual.VirtualShopRegistry;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class ShopEditorGui extends EditorInventoryGui {
   public enum Mode {
      SHOP_LIST,
      SHOP_OPTIONS,
      PRODUCT_OPTIONS,
      ROTATING_PRODUCTS,
      ROTATION_LIST,
      ROTATION_OPTIONS,
      ROTATION_ITEMS,
      LAYOUT_PICKER,
      MENU_SLOTS
   }

   public static final String KEY_CREATE = "__create__";
   public static final String KEY_BACK = "__back__";
   public static final String KEY_PAGE_PREV = "__page_prev__";
   public static final String KEY_PAGE_NEXT = "__page_next__";
   public static final String KEY_NAME = "__name__";
   public static final String KEY_DESCRIPTION = "__description__";
   public static final String KEY_ICON = "__icon__";
   public static final String KEY_ALIASES = "__aliases__";
   public static final String KEY_SLOTS = "__slots__";
   public static final String KEY_PAGES = "__pages__";
   public static final String KEY_PERMISSION = "__permission__";
   public static final String KEY_LAYOUTS = "__layouts__";
   public static final String KEY_BUYING = "__buying__";
   public static final String KEY_SELLING = "__selling__";
   public static final String KEY_PRODUCTS = "__products__";
   public static final String KEY_ROTATING = "__rotating__";
   public static final String KEY_ROTATIONS = "__rotations__";
   public static final String KEY_DELETE = "__delete__";
   public static final String KEY_PRICE = "__price__";
   public static final String KEY_TYPE = "__type__";
   public static final String KEY_ITEM = "__item__";
   public static final String KEY_COMMANDS = "__commands__";
   public static final String KEY_STOCK = "__stock__";
   public static final String KEY_LIMITS = "__limits__";
   public static final String KEY_RANKS = "__ranks__";
   public static final String KEY_PERMS = "__perms__";
   public static final String KEY_CURRENCY = "__currency__";
   public static final String KEY_ROTATION_NEW = "__rotation_new__";
   public static final String KEY_ROTATION_RESET = "__rotation_reset__";
   public static final String KEY_ROTATION_TYPE = "__rotation_type__";
   public static final String KEY_ROTATION_TIME = "__rotation_time__";
   public static final String KEY_ROTATION_SLOTS = "__rotation_slots__";
   public static final String KEY_ROTATION_ITEMS = "__rotation_items__";
   public static final String KEY_LAYOUT_MODE = "__layout_mode__";

   public static final int PRODUCT_PRICE_SLOT = 4;
   public static final int PRODUCT_ITEM_SLOT = 10;
   public static final int PRODUCT_TYPE_SLOT = 11;
   public static final int PRODUCT_COMMANDS_SLOT = 12;
   public static final int PRODUCT_STOCK_SLOT = 13;
   public static final int PRODUCT_LIMITS_SLOT = 14;
   public static final int PRODUCT_RANKS_SLOT = 15;
   public static final int PRODUCT_PERMS_SLOT = 16;
   public static final int PRODUCT_BACK_SLOT = 27;
   public static final int PRODUCT_DELETE_SLOT = 35;

   private static final String TITLE_LIST = "&0Virtual Shop Editor";
   private static final String TITLE_OPTIONS = "&0Shop Settings";
   private static final String TITLE_PRODUCT_OPTIONS = "&0Product Options";

   private final Mode mode;
   private final String shopId;
   private final String productKey;
   private final String rotationId;
   private final int page;
   private final Set<Integer> listSlots = new HashSet<>();

   private ShopEditorGui(Player player, Mode mode, String shopId, String productKey, String rotationId, int page) {
      super(player, CornerColor.YELLOW);
      this.mode = mode;
      this.shopId = shopId;
      this.productKey = productKey;
      this.rotationId = rotationId;
      this.page = Math.max(0, page);
   }

   public ShopEditorGui(Player player) {
      this(player, Mode.SHOP_LIST, null, null, null, 0);
   }

   public static ShopEditorGui shopList(Player player, int page) {
      return new ShopEditorGui(player, Mode.SHOP_LIST, null, null, null, page);
   }

   public static ShopEditorGui shopOptions(Player player, String shopId) {
      return new ShopEditorGui(player, Mode.SHOP_OPTIONS, shopId, null, null, 0);
   }

   public static ShopEditorGui shopLayout(Player player, String shopId) {
      return shopLayout(player, shopId, 1);
   }

   public static ShopEditorGui shopLayout(Player player, String shopId, int page) {
      VirtualShop shop = VirtualShopRegistry.get().shop(shopId);
      if (shop != null) {
         VirtualShopMenu.open(player, shop, page, VirtualShopMenu.ViewMode.EDIT_PRODUCTS, null);
      }
      return shopOptions(player, shopId);
   }

   public static ShopEditorGui productOptions(Player player, String shopId, String productKey) {
      return new ShopEditorGui(player, Mode.PRODUCT_OPTIONS, shopId, productKey, null, 0);
   }

   public static ShopEditorGui productOptions(Player player, String shopId, int productSlot) {
      VirtualShop shop = VirtualShopRegistry.get().shop(shopId);
      VirtualProduct product = shop == null ? null : shop.productAt(1, productSlot);
      return productOptions(player, shopId, product == null ? null : product.key());
   }

   public static ShopEditorGui rotatingProducts(Player player, String shopId, int page) {
      return new ShopEditorGui(player, Mode.ROTATING_PRODUCTS, shopId, null, null, page);
   }

   public static ShopEditorGui rotationList(Player player, String shopId, int page) {
      return new ShopEditorGui(player, Mode.ROTATION_LIST, shopId, null, null, page);
   }

   public static ShopEditorGui rotationOptions(Player player, String shopId, String rotationId) {
      return new ShopEditorGui(player, Mode.ROTATION_OPTIONS, shopId, null, rotationId, 0);
   }

   public static ShopEditorGui rotationItems(Player player, String shopId, String rotationId, int page) {
      return new ShopEditorGui(player, Mode.ROTATION_ITEMS, shopId, null, rotationId, page);
   }

   public static ShopEditorGui layoutPicker(Player player, String shopId) {
      return new ShopEditorGui(player, Mode.LAYOUT_PICKER, shopId, null, null, 0);
   }

   public static ShopEditorGui menuSlots(Player player, String shopId) {
      return new ShopEditorGui(player, Mode.MENU_SLOTS, shopId, null, null, 0);
   }

   public void openShopList() {
      this.listSlots.clear();
      ItemStack[] contents = this.beginPlain(GuiLayout.SIZE_LARGE, TITLE_LIST);
      GuiLayout.fillExcellentShopEditor(contents, false);
      List<VirtualShop> shops = VirtualShopRegistry.get().listedShops();
      int[] slots = GuiLayout.EXCELLENT_SHOP_SLOTS;
      int start = this.page * slots.length;
      int end = Math.min(start + slots.length, shops.size());
      for (int i = start; i < end; i++) {
         VirtualShop shop = shops.get(i);
         int slot = slots[i - start];
         contents[slot] = GuiItems.editorButton(
            shop.icon(),
            shop.name(),
            List.of(
               "#AAAAAAID: #FFFFFF" + shop.shopId(),
               "#AAAAAAItems: #FFFFFF" + shop.products().size(),
               "#AAAAAAPages: #FFFFFF" + shop.pages(),
               "",
               "#FFAA00▶ #AAAAAAClick to edit"
            )
         );
         this.listSlots.add(slot);
         this.bindSlot(slot, shop.shopId());
      }
      if (this.page > 0) {
         contents[GuiLayout.EXCELLENT_PREV_PAGE_SLOT] = GuiItems.editorButton(Material.ARROW, "#FFAA00Previous Page", List.of("#AAAAAAPage " + this.page));
         this.bindSlot(GuiLayout.EXCELLENT_PREV_PAGE_SLOT, KEY_PAGE_PREV);
      }
      if (end < shops.size()) {
         contents[GuiLayout.EXCELLENT_NEXT_PAGE_SLOT] = GuiItems.editorButton(Material.ARROW, "#FFAA00Next Page", List.of("#AAAAAAPage " + (this.page + 2)));
         this.bindSlot(GuiLayout.EXCELLENT_NEXT_PAGE_SLOT, KEY_PAGE_NEXT);
      }
      contents[GuiLayout.EXCELLENT_ADD_OR_RETURN_SLOT] = GuiItems.editorButton(
         Material.ANVIL,
         "#55FF55Add Shop",
         List.of("#AAAAAACreate a new GUI shop.", "", "#FFAA00▶ #AAAAAAClick to create")
      );
      this.bindSlot(GuiLayout.EXCELLENT_ADD_OR_RETURN_SLOT, KEY_CREATE);
      this.finishAndOpen(contents);
   }

   public void openShopOptions() {
      this.listSlots.clear();
      VirtualShop shop = VirtualShopRegistry.get().shop(this.shopId);
      if (shop == null) {
         this.player.sendMessage(LegacyColors.color("#FF5555Unknown shop."));
         shopList(this.player, 0).openShopList();
         return;
      }
      int menuSlot = shop.menuSlots().isEmpty() ? -1 : shop.menuSlots().get(0);
      ItemStack[] contents = this.beginPlain(GuiLayout.SIZE_LARGE, TITLE_OPTIONS);
      GuiLayout.fillExcellentShopEditor(contents, true);
      contents[10] = GuiItems.editorButton(Material.NAME_TAG, "#FFAA00Name", currentLore("Current", shop.name(), "Click to change"));
      this.bindSlot(10, KEY_NAME);
      ArrayList<String> descriptionLore = new ArrayList<>(shop.description().isEmpty() ? List.of("#AAAAAANo description.") : shop.description());
      descriptionLore.add("");
      descriptionLore.add("#FFAA00▶ #AAAAAAClick to change");
      contents[11] = GuiItems.editorButton(Material.LECTERN, "#FFAA00Description", descriptionLore);
      this.bindSlot(11, KEY_DESCRIPTION);
      contents[12] = GuiItems.editorButton(shop.icon(), "#FFAA00Icon", List.of("#AAAAAAJust a shop icon.", "", "#FFAA00▶ #AAAAAAClick inv. item to set"));
      this.bindSlot(12, KEY_ICON);
      contents[13] = GuiItems.editorButton(
         Material.COMMAND_BLOCK,
         "#FFAA00Aliases",
         List.of(
            "#AAAAAACommands: #FFFFFF" + (shop.aliases().isEmpty() ? "None" : String.join(", ", shop.aliases())),
            "",
            "#AAAAAACustom commands to open this shop.",
            "",
            "#FFAA00▶ #AAAAAAClick to edit"
         )
      );
      this.bindSlot(13, KEY_ALIASES);
      contents[14] = GuiItems.editorButton(Material.COMPASS, "#FFAA00Menu Slots", currentLore("Current", menuSlot < 0 ? "None" : "#" + menuSlot, "Click to change"));
      this.bindSlot(14, KEY_SLOTS);
      contents[15] = GuiItems.editorButton(Material.ENDER_PEARL, "#FFAA00Pages Amount", currentLore("Current", String.valueOf(shop.pages()), "Click to change"));
      this.bindSlot(15, KEY_PAGES);
      contents[16] = GuiItems.editorButton(
         shop.permissionRequired() ? Material.REDSTONE : Material.GUNPOWDER,
         "#FFAA00Permission Requirement",
         List.of(
            "#AAAAAAEnabled: #FFFFFF" + (shop.permissionRequired() ? "Yes" : "No"),
            "#AAAAAANode: #FFFFFF" + shop.permissionNode(),
            "",
            "#AAAAAAControls whether permission is required",
            "#AAAAAAto use this shop.",
            "",
            "#FFAA00▶ #AAAAAAClick to toggle"
         )
      );
      this.bindSlot(16, KEY_PERMISSION);
      contents[28] = GuiItems.editorButton(
         Material.GLOW_ITEM_FRAME,
         "#FFAA00Layouts",
         List.of(
            "#AAAAAAMode: #FFFFFF" + (shop.layoutPaginated() ? "Paginated" : "Global"),
            "#AAAAAALayout: #FFFFFF" + shop.layoutForPage(1),
            "",
            "#FFAA00▶ #AAAAAAClick to edit"
         )
      );
      this.bindSlot(28, KEY_LAYOUTS);
      contents[29] = GuiItems.editorButton(
         shop.buying() ? Material.LIME_DYE : Material.GRAY_DYE,
         "#FFAA00Buying",
         List.of(
            "#AAAAAAState: " + (shop.buying() ? "#55FF55Enabled" : "#FF5555Disabled"),
            "",
            "#AAAAAAControls whether players can",
            "#AAAAAAbuy items in this shop.",
            "",
            "#FFAA00▶ #AAAAAAClick to toggle"
         )
      );
      this.bindSlot(29, KEY_BUYING);
      contents[30] = GuiItems.editorButton(
         shop.selling() ? Material.LIME_DYE : Material.GRAY_DYE,
         "#FFAA00Selling",
         List.of(
            "#AAAAAAState: " + (shop.selling() ? "#55FF55Enabled" : "#FF5555Disabled"),
            "",
            "#AAAAAAControls whether players can",
            "#AAAAAAsell items to this shop.",
            "",
            "#FFAA00▶ #AAAAAAClick to toggle"
         )
      );
      this.bindSlot(30, KEY_SELLING);
      contents[32] = GuiItems.editorButton(
         Material.CHEST,
         "#FFAA00Normal Products",
         List.of("#AAAAAARegular, static shop items.", "#AAAAAAItems: #FFFFFF" + shop.normalProducts().size(), "", "#FFAA00▶ #AAAAAAClick to navigate")
      );
      this.bindSlot(32, KEY_PRODUCTS);
      contents[33] = GuiItems.editorButton(
         Material.ENDER_CHEST,
         "#FFAA00Rotating Products",
         List.of("#AAAAAAItems that will appear during", "#AAAAAAshop rotations only.", "#AAAAAAItems: #FFFFFF" + shop.rotatingProducts().size(), "", "#FFAA00▶ #AAAAAAClick to navigate")
      );
      this.bindSlot(33, KEY_ROTATING);
      contents[34] = GuiItems.editorButton(
         Material.CLOCK,
         "#FFAA00Rotations",
         List.of("#AAAAAAAdd dynamics to your shop", "#AAAAAAwith product rotations.", "#AAAAAARotations: #FFFFFF" + shop.rotations().size(), "", "#FFAA00▶ #AAAAAAClick to navigate")
      );
      this.bindSlot(34, KEY_ROTATIONS);
      contents[GuiLayout.EXCELLENT_ADD_OR_RETURN_SLOT] = GuiItems.editorButton(Material.IRON_DOOR, "#FFAA00Back", List.of("#AAAAAAReturn to the previous menu."));
      this.bindSlot(GuiLayout.EXCELLENT_ADD_OR_RETURN_SLOT, KEY_BACK);
      contents[GuiLayout.EXCELLENT_DELETE_SLOT] = GuiItems.editorButton(
         Material.BARRIER,
         "#FF5555Delete Shop",
         List.of("#AAAAAAPermanently deletes the shop", "#AAAAAAwith all settings and items.", "", "#FFAA00▶ #AAAAAAClick to delete")
      );
      this.bindSlot(GuiLayout.EXCELLENT_DELETE_SLOT, KEY_DELETE);
      this.finishAndOpen(contents);
   }

   public void openProductOptions() {
      this.listSlots.clear();
      VirtualShop shop = VirtualShopRegistry.get().shop(this.shopId);
      VirtualProduct product = shop == null ? null : shop.product(this.productKey);
      if (product == null) {
         this.player.sendMessage(LegacyColors.color("#FF5555No product found."));
         shopLayout(this.player, this.shopId);
         return;
      }
      ItemStack[] contents = this.beginPlain(GuiLayout.SIZE_MEDIUM, TITLE_PRODUCT_OPTIONS);
      GuiLayout.fillExcellentProductOptions(contents);
      boolean commandProduct = product.type() == ProductType.COMMAND;
      contents[PRODUCT_PRICE_SLOT] = GuiItems.editorButton(
         Material.EMERALD,
         "#FFAA00Price Manager",
         List.of(
            "#AAAAAAType: #FFFFFF" + product.pricing().type().name(),
            "#AAAAAACurrency: #FFFFFF" + product.currency().name(),
            "#AAAAAABuy: #55FF55" + (product.pricing().canBuy() ? product.pricing().buy() : "N/A"),
            "#AAAAAASell: #FFFFFF" + (product.pricing().canSell() ? product.pricing().sell() : "N/A"),
            "",
            "#FFAA00▶ #AAAAAAClick to edit"
         )
      );
      this.bindSlot(PRODUCT_PRICE_SLOT, KEY_PRICE);
      contents[PRODUCT_ITEM_SLOT] = product.createIcon();
      this.bindSlot(PRODUCT_ITEM_SLOT, KEY_ITEM);
      contents[PRODUCT_TYPE_SLOT] = GuiItems.editorButton(Material.ITEM_FRAME, "#FFAA00Product Type", currentLore("Current", product.type().name(), "Click to change"));
      this.bindSlot(PRODUCT_TYPE_SLOT, KEY_TYPE);
      if (commandProduct) {
         contents[PRODUCT_COMMANDS_SLOT] = GuiItems.editorButton(
            Material.COMMAND_BLOCK_MINECART,
            "#FFAA00Commands",
            List.of("#AAAAAATotal Commands: #FFFFFF" + product.commands().size(), "", "#FFAA00▶ #AAAAAAClick to edit")
         );
      } else {
         contents[PRODUCT_COMMANDS_SLOT] = GuiItems.editorButton(
            product.compareNbt() ? Material.POTION : Material.HONEY_BOTTLE,
            "#FFAA00Strict NBT Mode",
            List.of(
               "#AAAAAAEnabled: #FFFFFF" + (product.compareNbt() ? "Yes" : "No"),
               "",
               "#AAAAAADetermines the \"strictness\"",
               "#AAAAAAof item validation",
               "#AAAAAAwhen selling.",
               "",
               "#FFAA00▶ #AAAAAAClick to toggle"
            )
         );
      }
      this.bindSlot(PRODUCT_COMMANDS_SLOT, KEY_COMMANDS);
      contents[PRODUCT_STOCK_SLOT] = GuiItems.editorButton(
         Material.BARREL,
         "#FFAA00Global Stock",
         List.of(
            "#AAAAAAEnabled: #FFFFFF" + (product.stock().enabled() ? "Yes" : "No"),
            "#AAAAAACapacity: #FFFFFF" + (product.stock().capacity() < 0 ? "Unlimited" : product.stock().capacity()),
            "",
            "#FFAA00▶ #AAAAAAClick to edit"
         )
      );
      this.bindSlot(PRODUCT_STOCK_SLOT, KEY_STOCK);
      contents[PRODUCT_LIMITS_SLOT] = GuiItems.editorButton(
         Material.DROPPER,
         "#FFAA00Player Limits",
         List.of(
            "#AAAAAAEnabled: #FFFFFF" + (product.limits().enabled() ? "Yes" : "No"),
            "#AAAAAABuy: #FFFFFF" + (product.limits().buyLimit() < 0 ? "Unlimited" : product.limits().buyLimit()),
            "#AAAAAASell: #FFFFFF" + (product.limits().sellLimit() < 0 ? "Unlimited" : product.limits().sellLimit()),
            "",
            "#FFAA00▶ #AAAAAAClick to edit"
         )
      );
      this.bindSlot(PRODUCT_LIMITS_SLOT, KEY_LIMITS);
      contents[PRODUCT_RANKS_SLOT] = GuiItems.editorButton(
         Material.GOLDEN_HELMET,
         "#FFAA00Rank Requirements",
         List.of(
            "#AAAAAAAllowed: #FFFFFF" + (product.allowedRanks().isEmpty() ? "Any" : String.join(", ", product.allowedRanks())),
            "#AAAAAAForbidden: #FFFFFF" + (product.forbiddenRanks().isEmpty() ? "None" : String.join(", ", product.forbiddenRanks())),
            "",
            "#FFAA00▶ #AAAAAAClick to edit"
         )
      );
      this.bindSlot(PRODUCT_RANKS_SLOT, KEY_RANKS);
      contents[PRODUCT_PERMS_SLOT] = GuiItems.editorButton(
         Material.REDSTONE,
         "#FFAA00Permission Requirements",
         List.of(
            "#AAAAAARequired: #FFFFFF" + (product.requiredPermissions().isEmpty() ? "None" : String.join(", ", product.requiredPermissions())),
            "#AAAAAAForbidden: #FFFFFF" + (product.forbiddenPermissions().isEmpty() ? "None" : String.join(", ", product.forbiddenPermissions())),
            "",
            "#FFAA00▶ #AAAAAAClick to edit"
         )
      );
      this.bindSlot(PRODUCT_PERMS_SLOT, KEY_PERMS);
      contents[PRODUCT_BACK_SLOT] = GuiItems.editorButton(Material.IRON_DOOR, "#FFAA00Back", List.of("#AAAAAAReturn to the previous menu."));
      this.bindSlot(PRODUCT_BACK_SLOT, KEY_BACK);
      contents[PRODUCT_DELETE_SLOT] = GuiItems.editorButton(
         Material.BARRIER,
         "#FF5555Delete Product",
         List.of("#AAAAAAPermanently deletes the", "#AAAAAAproduct with all settings", "#AAAAAAand data.", "", "#FF5555▶ #AAAAAAPress Control + Q to delete")
      );
      this.bindSlot(PRODUCT_DELETE_SLOT, KEY_DELETE);
      this.finishAndOpen(contents);
   }

   public void openRotatingProducts() {
      this.listSlots.clear();
      VirtualShop shop = VirtualShopRegistry.get().shop(this.shopId);
      ItemStack[] contents = this.beginPlain(45, "&0Rotating Products");
      ItemStack gray = GuiItems.fillerHidden(Material.GRAY_STAINED_GLASS_PANE);
      ItemStack black = GuiItems.fillerHidden(Material.BLACK_STAINED_GLASS_PANE);
      for (int slot = 0; slot < 36; slot++) {
         contents[slot] = gray.clone();
      }
      for (int slot = 36; slot < 45; slot++) {
         contents[slot] = black.clone();
      }
      List<VirtualProduct> products = shop == null ? List.of() : shop.rotatingProducts();
      int start = this.page * 36;
      int end = Math.min(start + 36, products.size());
      for (int i = start; i < end; i++) {
         VirtualProduct product = products.get(i);
         contents[i - start] = VirtualShopMenu.editorProductItem(product);
         this.listSlots.add(i - start);
         this.bindSlot(i - start, product.key());
      }
      contents[36] = GuiItems.editorButton(Material.IRON_DOOR, "#FFAA00Back", List.of("#AAAAAAReturn to shop settings."));
      this.bindSlot(36, KEY_BACK);
      if (this.page > 0) {
         contents[39] = GuiItems.editorButton(Material.ARROW, "#FFAA00Previous", List.of());
         this.bindSlot(39, KEY_PAGE_PREV);
      }
      contents[40] = GuiItems.editorButton(Material.ANVIL, "#55FF55Add Rotating Product", List.of("#AAAAAADrag an item here to create."));
      this.bindSlot(40, KEY_CREATE);
      if (end < products.size()) {
         contents[41] = GuiItems.editorButton(Material.ARROW, "#FFAA00Next", List.of());
         this.bindSlot(41, KEY_PAGE_NEXT);
      }
      this.finishAndOpen(contents);
   }

   public void openRotationList() {
      this.listSlots.clear();
      VirtualShop shop = VirtualShopRegistry.get().shop(this.shopId);
      ItemStack[] contents = this.beginPlain(45, "&0Shop Rotations");
      ItemStack gray = GuiItems.fillerHidden(Material.GRAY_STAINED_GLASS_PANE);
      ItemStack black = GuiItems.fillerHidden(Material.BLACK_STAINED_GLASS_PANE);
      for (int slot = 0; slot < 36; slot++) {
         contents[slot] = gray.clone();
      }
      for (int slot = 36; slot < 45; slot++) {
         contents[slot] = black.clone();
      }
      List<ShopRotation> rotations = shop == null ? List.of() : new ArrayList<>(shop.rotations().values());
      int start = this.page * 36;
      int end = Math.min(start + 36, rotations.size());
      for (int i = start; i < end; i++) {
         ShopRotation rotation = rotations.get(i);
         contents[i - start] = GuiItems.editorButton(
            rotation.icon(),
            "#FFAA00" + rotation.id(),
            List.of("#AAAAAAType: #FFFFFF" + rotation.refreshType().name(), "", "#FFAA00▶ #AAAAAAClick to edit")
         );
         this.listSlots.add(i - start);
         this.bindSlot(i - start, rotation.id());
      }
      contents[36] = GuiItems.editorButton(Material.IRON_DOOR, "#FFAA00Back", List.of("#AAAAAAReturn to shop settings."));
      this.bindSlot(36, KEY_BACK);
      contents[41] = GuiItems.editorButton(Material.ANVIL, "#55FF55New Rotation", List.of("#AAAAAAClick to create."));
      this.bindSlot(41, KEY_ROTATION_NEW);
      this.finishAndOpen(contents);
   }

   public void openRotationOptions() {
      this.listSlots.clear();
      VirtualShop shop = VirtualShopRegistry.get().shop(this.shopId);
      ShopRotation rotation = shop == null ? null : shop.rotation(this.rotationId);
      if (rotation == null) {
         rotationList(this.player, this.shopId, 0).openRotationList();
         return;
      }
      ItemStack[] contents = this.beginPlain(45, "&0Rotation Options");
      GuiLayout.fillExcellentProductOptions(contents);
      contents[0] = GuiItems.editorButton(Material.PLAYER_HEAD, "#FFAA00Force Rotation", List.of("#AAAAAARefresh this rotation now.", "", "#FFAA00▶ #AAAAAAClick"));
      this.bindSlot(0, KEY_ROTATION_RESET);
      contents[8] = GuiItems.editorButton(Material.BARRIER, "#FF5555Delete Rotation", List.of("#AAAAAARemove this rotation.", "", "#FF5555▶ #AAAAAAClick"));
      this.bindSlot(8, KEY_DELETE);
      contents[4] = GuiItems.editorButton(rotation.icon(), "#FFAA00Icon", List.of("#AAAAAADrag an item to set."));
      this.bindSlot(4, KEY_ICON);
      contents[19] = GuiItems.editorButton(Material.OAK_HANGING_SIGN, "#FFAA00Type", currentLore("Current", rotation.refreshType().name(), "Click to toggle"));
      this.bindSlot(19, KEY_ROTATION_TYPE);
      contents[21] = GuiItems.editorButton(
         Material.CLOCK,
         "#FFAA00Schedule",
         List.of(
            rotation.refreshType() == gg.drak.opendonut.shop.virtual.ShopEnums.RefreshType.INTERVAL
               ? "#AAAAAAInterval: #FFFFFF" + rotation.intervalSeconds() + "s"
               : "#AAAAAAFixed times configured",
            "",
            "#FFAA00▶ #AAAAAAClick to edit"
         )
      );
      this.bindSlot(21, KEY_ROTATION_TIME);
      contents[23] = GuiItems.editorButton(Material.MAP, "#FFAA00Slots", List.of("#AAAAAAPick slots filled by this rotation.", "", "#FFAA00▶ #AAAAAAClick"));
      this.bindSlot(23, KEY_ROTATION_SLOTS);
      contents[25] = GuiItems.editorButton(Material.CHEST, "#FFAA00Items", List.of("#AAAAAAWeighted rotating products.", "#AAAAAAItems: #FFFFFF" + rotation.itemWeights().size(), "", "#FFAA00▶ #AAAAAAClick"));
      this.bindSlot(25, KEY_ROTATION_ITEMS);
      contents[40] = GuiItems.editorButton(Material.IRON_DOOR, "#FFAA00Back", List.of("#AAAAAAReturn to rotations."));
      this.bindSlot(40, KEY_BACK);
      this.finishAndOpen(contents);
   }

   public void openRotationItems() {
      this.listSlots.clear();
      VirtualShop shop = VirtualShopRegistry.get().shop(this.shopId);
      ShopRotation rotation = shop == null ? null : shop.rotation(this.rotationId);
      ItemStack[] contents = this.beginPlain(45, "&0Rotation Items");
      ItemStack gray = GuiItems.fillerHidden(Material.GRAY_STAINED_GLASS_PANE);
      ItemStack black = GuiItems.fillerHidden(Material.BLACK_STAINED_GLASS_PANE);
      for (int slot = 0; slot < 36; slot++) {
         contents[slot] = gray.clone();
      }
      for (int slot = 36; slot < 45; slot++) {
         contents[slot] = black.clone();
      }
      List<VirtualProduct> products = shop == null ? List.of() : shop.rotatingProducts();
      int start = this.page * 36;
      int end = Math.min(start + 36, products.size());
      for (int i = start; i < end; i++) {
         VirtualProduct product = products.get(i);
         boolean selected = rotation != null && rotation.itemWeights().containsKey(product.key());
         ItemStack icon = product.createIcon();
         ItemMeta meta = icon.getItemMeta();
         if (meta != null) {
            meta.setLore(List.of(
               LegacyColors.color(selected ? "#55FF55In rotation" : "#AAAAAAClick to add"),
               LegacyColors.color("#AAAAAAWeight: #FFFFFF" + (selected ? rotation.itemWeights().get(product.key()) : "1"))
            ));
            icon.setItemMeta(meta);
         }
         contents[i - start] = icon;
         this.listSlots.add(i - start);
         this.bindSlot(i - start, product.key());
      }
      contents[36] = GuiItems.editorButton(Material.IRON_DOOR, "#FFAA00Back", List.of());
      this.bindSlot(36, KEY_BACK);
      this.finishAndOpen(contents);
   }

   public void openLayoutPicker() {
      this.listSlots.clear();
      VirtualShop shop = VirtualShopRegistry.get().shop(this.shopId);
      ItemStack[] contents = this.beginPlain(GuiLayout.SIZE_MEDIUM, "&0Shop Layouts");
      GuiLayout.fillExcellentProductOptions(contents);
      contents[10] = GuiItems.editorButton(
         Material.REPEATER,
         "#FFAA00Layout Mode",
         currentLore("Current", shop != null && shop.layoutPaginated() ? "Paginated" : "Global", "Click to toggle")
      );
      this.bindSlot(10, KEY_LAYOUT_MODE);
      List<String> layouts = VirtualShopRegistry.get().layoutIds();
      int[] slots = {12, 13, 14, 15, 16, 21, 22, 23, 24, 25};
      for (int i = 0; i < layouts.size() && i < slots.length; i++) {
         String id = layouts.get(i);
         boolean selected = shop != null && id.equalsIgnoreCase(shop.layoutForPage(1));
         contents[slots[i]] = GuiItems.editorButton(
            selected ? Material.LIME_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE,
            (selected ? "#55FF55" : "#FFAA00") + id,
            List.of("#FFAA00▶ #AAAAAAClick to apply")
         );
         this.listSlots.add(slots[i]);
         this.bindSlot(slots[i], id);
      }
      contents[27] = GuiItems.editorButton(Material.IRON_DOOR, "#FFAA00Back", List.of());
      this.bindSlot(27, KEY_BACK);
      this.finishAndOpen(contents);
   }

   public void openMenuSlots() {
      this.listSlots.clear();
      VirtualShop shop = VirtualShopRegistry.get().shop(this.shopId);
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_SMALL, "&0Menu Slots");
      boolean[] usedByOther = new boolean[27];
      for (VirtualShop other : VirtualShopRegistry.get().shops()) {
         if (shop != null && other.shopId().equals(shop.shopId())) {
            continue;
         }
         for (int slot : other.menuSlots()) {
            if (slot >= 0 && slot < 27) {
               usedByOther[slot] = true;
            }
         }
      }
      for (int slot = 0; slot < 27; slot++) {
         boolean selected = shop != null && shop.menuSlots().contains(slot);
         Material material = selected ? Material.LIME_STAINED_GLASS_PANE : usedByOther[slot] ? Material.RED_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE;
         contents[slot] = GuiItems.editorButton(material, "#FFFFFFSlot " + slot, List.of(selected ? "#55FF55Selected" : usedByOther[slot] ? "#FF5555Used by another shop" : "#AAAAAAClick to toggle"));
         this.bindSlot(slot, "slot_" + slot);
      }
      this.finishAndOpen(contents);
   }

   private static List<String> currentLore(String label, String value, String click) {
      return List.of("#AAAAAA" + label + ": #FFFFFF" + value, "", "#FFAA00▶ #AAAAAA" + click);
   }

   public Mode getMode() {
      return this.mode;
   }

   public String getShopId() {
      return this.shopId;
   }

   public String getProductKey() {
      return this.productKey;
   }

   public String getRotationId() {
      return this.rotationId;
   }

   public int getProductSlot() {
      VirtualShop shop = VirtualShopRegistry.get().shop(this.shopId);
      VirtualProduct product = shop == null ? null : shop.product(this.productKey);
      return product == null ? -1 : product.slot();
   }

   public int getPage() {
      return this.page;
   }

   public Player getPlayer() {
      return this.player;
   }

   public Set<Integer> getEditableSlots() {
      return Set.of();
   }

   public boolean isListSlot(int slot) {
      return this.listSlots.contains(slot);
   }

   public String getShopAtListSlot(int slot) {
      return this.getKeyAtSlot(slot);
   }

   public void refresh() {
      switch (this.mode) {
         case SHOP_LIST -> this.openShopList();
         case SHOP_OPTIONS -> this.openShopOptions();
         case PRODUCT_OPTIONS -> this.openProductOptions();
         case ROTATING_PRODUCTS -> this.openRotatingProducts();
         case ROTATION_LIST -> this.openRotationList();
         case ROTATION_OPTIONS -> this.openRotationOptions();
         case ROTATION_ITEMS -> this.openRotationItems();
         case LAYOUT_PICKER -> this.openLayoutPicker();
         case MENU_SLOTS -> this.openMenuSlots();
      }
   }

   public static String createFreshKey(VirtualShop shop, int slot) {
      String base = ("slot_" + slot + "_" + System.currentTimeMillis()).toLowerCase();
      if (shop.product(base) == null) {
         return base;
      }
      return base + "_" + shop.products().size();
   }

   public static ItemStack pickedPreview(VirtualProduct product) {
      return ProductPickupCache.tag(VirtualShopMenu.editorProductItem(product), "", product);
   }
}
