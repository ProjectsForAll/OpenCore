package gg.drak.opendonut.shop;

import gg.drak.opendonut.gui.CornerColor;
import gg.drak.opendonut.gui.EditorInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.shop.ShopYamlStore.ShopCategory;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class ShopEditorGui extends EditorInventoryGui {
   public enum Mode {
      SHOP_LIST,
      SHOP_OPTIONS,
      SHOP_LAYOUT,
      PRODUCT_OPTIONS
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
   private static final String TITLE_PRODUCTS = "&0Edit Products";
   private static final String TITLE_PRODUCT_OPTIONS = "&0Product Options";

   private final Mode mode;
   private final String shopId;
   private final int productSlot;
   private final int page;
   private final Set<Integer> editableSlots = new HashSet<>();
   private final Set<Integer> listSlots = new HashSet<>();
   private int layoutSize = 27;

   private ShopEditorGui(Player player, Mode mode, String shopId, int productSlot, int page) {
      super(player, CornerColor.YELLOW);
      this.mode = mode;
      this.shopId = shopId;
      this.productSlot = productSlot;
      this.page = Math.max(0, page);
   }

   public ShopEditorGui(Player player) {
      this(player, Mode.SHOP_LIST, null, -1, 0);
   }

   public static ShopEditorGui shopList(Player player, int page) {
      return new ShopEditorGui(player, Mode.SHOP_LIST, null, -1, page);
   }

   public static ShopEditorGui shopOptions(Player player, String shopId) {
      return new ShopEditorGui(player, Mode.SHOP_OPTIONS, shopId, -1, 0);
   }

   public static ShopEditorGui shopLayout(Player player, String shopId) {
      return new ShopEditorGui(player, Mode.SHOP_LAYOUT, shopId, -1, 0);
   }

   public static ShopEditorGui productOptions(Player player, String shopId, int productSlot) {
      return new ShopEditorGui(player, Mode.PRODUCT_OPTIONS, shopId, productSlot, 0);
   }

   public void openShopList() {
      this.editableSlots.clear();
      this.listSlots.clear();

      ItemStack[] contents = this.beginPlain(GuiLayout.SIZE_LARGE, TITLE_LIST);
      GuiLayout.fillExcellentShopEditor(contents, false);

      List<ShopCategory> shops = ShopYamlStore.listEditorShops();
      int[] slots = GuiLayout.EXCELLENT_SHOP_SLOTS;
      int perPage = slots.length;
      int start = this.page * perPage;
      int end = Math.min(start + perPage, shops.size());

      for (int i = start; i < end; i++) {
         ShopCategory shop = shops.get(i);
         int slot = slots[i - start];
         int products = ShopYamlStore.loadItems(shop.shopId()).size();
         int size = ShopYamlStore.getShopSize(shop.shopId());
         Material icon = Material.matchMaterial(shop.material());
         contents[slot] = GuiItems.editorButton(
            icon == null ? Material.CHEST : icon,
            shop.name() == null || shop.name().isBlank() ? shop.shopId() : shop.name(),
            List.of(
               "#AAAAAAID: #FFFFFF" + shop.shopId(),
               "#AAAAAAItems: #FFFFFF" + products,
               "#AAAAAAPages: #FFFFFF" + Math.max(1, size / 27),
               "",
               "#FFAA00▶ #AAAAAAClick to edit"
            )
         );
         this.listSlots.add(slot);
         this.bindSlot(slot, shop.shopId());
      }

      if (this.page > 0) {
         contents[GuiLayout.EXCELLENT_PREV_PAGE_SLOT] = GuiItems.editorButton(
            Material.ARROW,
            "#FFAA00Previous Page",
            List.of("#AAAAAAPage " + this.page)
         );
         this.bindSlot(GuiLayout.EXCELLENT_PREV_PAGE_SLOT, KEY_PAGE_PREV);
      }
      if (end < shops.size()) {
         contents[GuiLayout.EXCELLENT_NEXT_PAGE_SLOT] = GuiItems.editorButton(
            Material.ARROW,
            "#FFAA00Next Page",
            List.of("#AAAAAAPage " + (this.page + 2))
         );
         this.bindSlot(GuiLayout.EXCELLENT_NEXT_PAGE_SLOT, KEY_PAGE_NEXT);
      }

      contents[GuiLayout.EXCELLENT_ADD_OR_RETURN_SLOT] = GuiItems.editorButton(
         Material.ANVIL,
         "#55FF55Add Shop",
         List.of(
            "#AAAAAACreate a new GUI shop.",
            "",
            "#FFAA00▶ #AAAAAAClick to create"
         )
      );
      this.bindSlot(GuiLayout.EXCELLENT_ADD_OR_RETURN_SLOT, KEY_CREATE);
      this.finishAndOpen(contents);
   }

   public void openShopOptions() {
      this.editableSlots.clear();
      this.listSlots.clear();

      ShopCategory category = ShopYamlStore.getCategory(this.shopId);
      String displayName = category != null && category.name() != null ? category.name() : this.shopId;
      List<String> description = category != null ? category.lore() : List.of();
      int menuSlot = category != null ? category.slot() : -1;
      int size = ShopYamlStore.getShopSize(this.shopId);
      int products = ShopYamlStore.loadItems(this.shopId).size();
      Material iconMaterial = category == null ? Material.CHEST : Material.matchMaterial(category.material());
      if (iconMaterial == null) {
         iconMaterial = Material.CHEST;
      }

      ItemStack[] contents = this.beginPlain(GuiLayout.SIZE_LARGE, TITLE_OPTIONS);
      GuiLayout.fillExcellentShopEditor(contents, true);

      contents[10] = GuiItems.editorButton(
         Material.NAME_TAG,
         "#FFAA00Name",
         currentLore("Current", displayName, "Click to change")
      );
      this.bindSlot(10, KEY_NAME);

      ArrayList<String> descriptionLore = new ArrayList<>();
      if (description.isEmpty()) {
         descriptionLore.add("#AAAAAANo description.");
      } else {
         descriptionLore.addAll(description);
      }
      descriptionLore.add("");
      descriptionLore.add("#FFAA00▶ #AAAAAAClick to change");
      contents[11] = GuiItems.editorButton(Material.LECTERN, "#FFAA00Description", descriptionLore);
      this.bindSlot(11, KEY_DESCRIPTION);

      contents[12] = GuiItems.editorButton(
         iconMaterial,
         "#FFAA00Icon",
         List.of(
            "#AAAAAAJust a shop icon.",
            "",
            "#FFAA00▶ #AAAAAAClick inv. item to set"
         )
      );
      this.bindSlot(12, KEY_ICON);

      contents[13] = GuiItems.editorButton(
         Material.COMMAND_BLOCK,
         "#FFAA00Aliases",
         List.of(
            "#AAAAAAOpenDonut shops open from /shop.",
            "",
            "#FFAA00▶ #AAAAAANot used"
         )
      );
      this.bindSlot(13, KEY_ALIASES);

      contents[14] = GuiItems.editorButton(
         Material.COMPASS,
         "#FFAA00Menu Slots",
         currentLore(
            "Current",
            menuSlot < 0 ? "None" : "#" + menuSlot,
            "Click to change"
         )
      );
      this.bindSlot(14, KEY_SLOTS);

      contents[15] = GuiItems.editorButton(
         Material.ENDER_PEARL,
         "#FFAA00Pages Amount",
         currentLore("Current", size + " slots", "Click to cycle size")
      );
      this.bindSlot(15, KEY_PAGES);

      contents[16] = GuiItems.editorButton(
         Material.GUNPOWDER,
         "#FFAA00Permission Requirement",
         List.of(
            "#AAAAAAEnabled: #FFFFFFNo",
            "#AAAAAANode: #FFFFFFNone",
            "",
            "#AAAAAAControls whether permission is required",
            "#AAAAAAto use this shop.",
            "",
            "#FFAA00▶ #AAAAAANot used"
         )
      );
      this.bindSlot(16, KEY_PERMISSION);

      contents[28] = GuiItems.editorButton(
         Material.GLOW_ITEM_FRAME,
         "#FFAA00Layouts",
         List.of(
            "#AAAAAAApply custom layout(s) across your shop.",
            "",
            "#FFAA00▶ #AAAAAAUses shop size"
         )
      );
      this.bindSlot(28, KEY_LAYOUTS);

      contents[29] = GuiItems.editorButton(
         Material.LIME_DYE,
         "#FFAA00Buying",
         List.of(
            "#AAAAAAState: #55FF55Enabled",
            "",
            "#AAAAAAControls whether players can",
            "#AAAAAAbuy items in this shop.",
            "",
            "#FFAA00▶ #AAAAAAAlways enabled"
         )
      );
      this.bindSlot(29, KEY_BUYING);

      contents[30] = GuiItems.editorButton(
         Material.GRAY_DYE,
         "#FFAA00Selling",
         List.of(
            "#AAAAAAState: #FF5555Disabled",
            "",
            "#AAAAAAControls whether players can",
            "#AAAAAAsell items to this shop.",
            "",
            "#FFAA00▶ #AAAAAANot used"
         )
      );
      this.bindSlot(30, KEY_SELLING);

      contents[32] = GuiItems.editorButton(
         Material.CHEST,
         "#FFAA00Normal Products",
         List.of(
            "#AAAAAARegular, static shop items.",
            "#AAAAAAItems: #FFFFFF" + products,
            "",
            "#FFAA00▶ #AAAAAAClick to navigate"
         )
      );
      this.bindSlot(32, KEY_PRODUCTS);

      contents[33] = GuiItems.editorButton(
         Material.ENDER_CHEST,
         "#FFAA00Rotating Products",
         List.of(
            "#AAAAAAItems that will appear during",
            "#AAAAAAshop rotations only.",
            "",
            "#FFAA00▶ #AAAAAANot used"
         )
      );
      this.bindSlot(33, KEY_ROTATING);

      contents[34] = GuiItems.editorButton(
         Material.CLOCK,
         "#FFAA00Rotations",
         List.of(
            "#AAAAAAAdd dynamics to your shop",
            "#AAAAAAwith product rotations.",
            "",
            "#FFAA00▶ #AAAAAANot used"
         )
      );
      this.bindSlot(34, KEY_ROTATIONS);

      contents[GuiLayout.EXCELLENT_ADD_OR_RETURN_SLOT] = GuiItems.editorButton(
         Material.IRON_DOOR,
         "#FFAA00Back",
         List.of("#AAAAAAReturn to the previous menu.")
      );
      this.bindSlot(GuiLayout.EXCELLENT_ADD_OR_RETURN_SLOT, KEY_BACK);

      contents[GuiLayout.EXCELLENT_DELETE_SLOT] = GuiItems.editorButton(
         Material.BARRIER,
         "#FF5555Delete Shop",
         List.of(
            "#AAAAAAPermanently deletes the shop",
            "#AAAAAAwith all settings and items.",
            "",
            "#FFAA00▶ #AAAAAAClick to delete"
         )
      );
      this.bindSlot(GuiLayout.EXCELLENT_DELETE_SLOT, KEY_DELETE);
      this.finishAndOpen(contents);
   }

   public void openShopLayout() {
      this.layoutSize = ShopYamlStore.getShopSize(this.shopId);
      int backSlot = ShopYamlStore.getBackSlot(this.shopId);
      this.editableSlots.clear();
      this.listSlots.clear();

      ItemStack[] contents = this.beginPlain(GuiLayout.SIZE_LARGE, TITLE_PRODUCTS);
      ItemStack gray = GuiItems.fillerHidden(Material.GRAY_STAINED_GLASS_PANE);
      ItemStack black = GuiItems.fillerHidden(Material.BLACK_STAINED_GLASS_PANE);
      for (int slot = this.layoutSize; slot < 45 && slot < contents.length; slot++) {
         contents[slot] = gray.clone();
      }
      for (int slot = 45; slot < 54 && slot < contents.length; slot++) {
         contents[slot] = black.clone();
      }

      Map<String, ShopYamlStore.ShopItemEntry> items = ShopYamlStore.loadItems(this.shopId);
      for (int slot = 0; slot < this.layoutSize; slot++) {
         if (slot == backSlot) {
            contents[slot] = GuiItems.editorButton(
               Material.RED_STAINED_GLASS_PANE,
               "#FF5555Back Button",
               List.of("#AAAAAAReserved shop back button slot.")
            );
            continue;
         }

         ShopYamlStore.ShopItemEntry entry = findEntryAtSlot(items, slot);
         if (entry != null) {
            contents[slot] = toDisplayItem(entry);
         }
         this.editableSlots.add(slot);
      }

      if (this.layoutSize <= GuiLayout.EXCELLENT_ADD_OR_RETURN_SLOT) {
         contents[GuiLayout.EXCELLENT_ADD_OR_RETURN_SLOT] = GuiItems.editorButton(
            Material.IRON_DOOR,
            "#FFAA00Back",
            List.of("#AAAAAAReturn to shop settings.")
         );
         this.bindSlot(GuiLayout.EXCELLENT_ADD_OR_RETURN_SLOT, KEY_BACK);
      }
      this.finishAndOpen(contents);
   }

   public void openProductOptions() {
      this.editableSlots.clear();
      this.listSlots.clear();

      ShopYamlStore.ShopItemEntry entry = ShopYamlStore.getItemBySlot(this.shopId, this.productSlot);
      if (entry == null) {
         this.player.sendMessage(LegacyColors.color("#FF5555No product in that slot."));
         ShopEditorGui.shopLayout(this.player, this.shopId).openShopLayout();
         return;
      }

      ItemStack[] contents = this.beginPlain(GuiLayout.SIZE_MEDIUM, TITLE_PRODUCT_OPTIONS);
      GuiLayout.fillExcellentProductOptions(contents);

      boolean commandProduct = entry.giveCommand() != null && !entry.giveCommand().isBlank();
      contents[PRODUCT_PRICE_SLOT] = GuiItems.editorButton(
         Material.EMERALD,
         "#FFAA00Price Manager",
         List.of(
            "#AAAAAAType: #FFFFFFFlat",
            "#AAAAAABuy: #55FF55" + entry.price(),
            "#AAAAAASell: #FFFFFFN/A",
            "",
            "#AAAAAAAdjust the product price here.",
            "",
            "#FFAA00▶ #AAAAAAClick to open"
         )
      );
      this.bindSlot(PRODUCT_PRICE_SLOT, KEY_PRICE);

      contents[PRODUCT_ITEM_SLOT] = toDisplayItem(entry);
      this.bindSlot(PRODUCT_ITEM_SLOT, KEY_ITEM);

      contents[PRODUCT_TYPE_SLOT] = GuiItems.editorButton(
         Material.ITEM_FRAME,
         "#FFAA00Product Type",
         currentLore("Current", commandProduct ? "Command" : "Item", "Click to change")
      );
      this.bindSlot(PRODUCT_TYPE_SLOT, KEY_TYPE);

      if (commandProduct) {
         contents[PRODUCT_COMMANDS_SLOT] = GuiItems.editorButton(
            Material.COMMAND_BLOCK_MINECART,
            "#FFAA00Commands",
            List.of(
               "#AAAAAATotal Commands: #FFFFFF1",
               "",
               "#AAAAAACommands to run when",
               "#AAAAAAa player buys this item.",
               "",
               "#FFAA00▶ #AAAAAAClick to edit"
            )
         );
      } else {
         contents[PRODUCT_COMMANDS_SLOT] = GuiItems.editorButton(
            Material.POTION,
            "#FFAA00Strict NBT Mode",
            List.of(
               "#AAAAAAEnabled: #FFFFFFNo",
               "",
               "#AAAAAADetermines the \"strictness\"",
               "#AAAAAAof item validation",
               "#AAAAAAwhen selling.",
               "",
               "#FFAA00▶ #AAAAAANot used"
            )
         );
      }
      this.bindSlot(PRODUCT_COMMANDS_SLOT, KEY_COMMANDS);

      contents[PRODUCT_STOCK_SLOT] = GuiItems.editorButton(
         Material.BARREL,
         "#FFAA00Global Stock",
         List.of(
            "#AAAAAAControls product limits on",
            "#55FF55per server #AAAAAAbasis.",
            "",
            "#FFAA00▶ #AAAAAAUnlimited"
         )
      );
      this.bindSlot(PRODUCT_STOCK_SLOT, KEY_STOCK);

      contents[PRODUCT_LIMITS_SLOT] = GuiItems.editorButton(
         Material.DROPPER,
         "#FFAA00Player Limits",
         List.of(
            "#AAAAAAControls product limits on",
            "#FF5555per player #AAAAAAbasis.",
            "",
            "#FFAA00▶ #AAAAAAUnlimited"
         )
      );
      this.bindSlot(PRODUCT_LIMITS_SLOT, KEY_LIMITS);

      contents[PRODUCT_RANKS_SLOT] = GuiItems.editorButton(
         Material.GOLDEN_HELMET,
         "#FFAA00Rank Requirements",
         List.of(
            "#AAAAAASets product availability",
            "#AAAAAAbased on player groups.",
            "",
            "#FFAA00▶ #AAAAAANot used"
         )
      );
      this.bindSlot(PRODUCT_RANKS_SLOT, KEY_RANKS);

      contents[PRODUCT_PERMS_SLOT] = GuiItems.editorButton(
         Material.REDSTONE,
         "#FFAA00Permission Requirements",
         List.of(
            "#AAAAAASets product availability",
            "#AAAAAAbased on player permissions.",
            "",
            "#FFAA00▶ #AAAAAANot used"
         )
      );
      this.bindSlot(PRODUCT_PERMS_SLOT, KEY_PERMS);

      contents[PRODUCT_BACK_SLOT] = GuiItems.editorButton(
         Material.IRON_DOOR,
         "#FFAA00Back",
         List.of("#AAAAAAReturn to the previous menu.")
      );
      this.bindSlot(PRODUCT_BACK_SLOT, KEY_BACK);

      contents[PRODUCT_DELETE_SLOT] = GuiItems.editorButton(
         Material.BARRIER,
         "#FF5555Delete Product",
         List.of(
            "#AAAAAAPermanently deletes the",
            "#AAAAAAproduct with all settings",
            "#AAAAAAand data.",
            "",
            "#FF5555▶ #AAAAAAPress Control + Q to delete"
         )
      );
      this.bindSlot(PRODUCT_DELETE_SLOT, KEY_DELETE);
      this.finishAndOpen(contents);
   }

   private static List<String> currentLore(String label, String value, String click) {
      return List.of(
         "#AAAAAA" + label + ": #FFFFFF" + value,
         "",
         "#FFAA00▶ #AAAAAA" + click
      );
   }

   private ShopYamlStore.ShopItemEntry findEntryAtSlot(Map<String, ShopYamlStore.ShopItemEntry> items, int slot) {
      for (ShopYamlStore.ShopItemEntry entry : items.values()) {
         if (entry.slot() == slot) {
            return entry;
         }
      }
      return null;
   }

   private ItemStack toDisplayItem(ShopYamlStore.ShopItemEntry entry) {
      Material material = Material.matchMaterial(entry.material());
      ItemStack icon = ShopItemMetadata.buildPurchaseTemplate(
         material == null ? Material.STONE : material,
         entry.displayName() == null ? "#FFFFFF" + entry.key() : entry.displayName(),
         List.of(),
         entry.enchantments(),
         entry.effects()
      );
      icon.setAmount(Math.max(1, Math.min(entry.amount(), icon.getMaxStackSize())));
      ItemMeta meta = icon.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(LegacyColors.color(entry.displayName() == null ? "#FFFFFF" + entry.key() : entry.displayName()));
         ArrayList<String> lore = new ArrayList<>();
         lore.add(LegacyColors.color("#AAAAAAHandler: #FFFFFF" + (entry.giveCommand() == null ? "Item" : "Command")));
         lore.add(LegacyColors.color("#AAAAAAPrice Type: #FFFFFFFlat"));
         lore.add(LegacyColors.color("#AAAAAABuy Price: #55FF55" + entry.price()));
         lore.add(LegacyColors.color("#AAAAAASell Price: #FFFFFFN/A"));
         lore.add("");
         lore.add(LegacyColors.color("#AAAAAAYou can freely move this product"));
         lore.add(LegacyColors.color("#AAAAAAbetween slots."));
         lore.add("");
         lore.add(LegacyColors.color("#FFAA00▶ #AAAAAALeft-Click to edit"));
         lore.add(LegacyColors.color("#FFAA00▶ #AAAAAARight-Click to pick"));
         meta.setLore(lore);
         icon.setItemMeta(meta);
      }
      return icon;
   }

   public Mode getMode() {
      return this.mode;
   }

   public String getShopId() {
      return this.shopId;
   }

   public int getProductSlot() {
      return this.productSlot;
   }

   public int getPage() {
      return this.page;
   }

   public Player getPlayer() {
      return this.player;
   }

   public Set<Integer> getEditableSlots() {
      return this.editableSlots;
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
         case SHOP_LAYOUT -> this.openShopLayout();
         case PRODUCT_OPTIONS -> this.openProductOptions();
      }
   }
}
