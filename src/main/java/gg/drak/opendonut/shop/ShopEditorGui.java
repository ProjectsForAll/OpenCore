package gg.drak.opendonut.shop;

import gg.drak.opendonut.editor.EditorMenus;
import gg.drak.opendonut.gui.CornerColor;
import gg.drak.opendonut.gui.EditorInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.util.LegacyColors;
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
      SHOP_LAYOUT,
      PRODUCT_OPTIONS
   }

   private final Mode mode;
   private final String shopId;
   private final int productSlot;
   private final Set<Integer> editableSlots = new HashSet<>();
   private final Set<Integer> listSlots = new HashSet<>();
   private int layoutSize = 27;

   private ShopEditorGui(Player player, Mode mode, String shopId, int productSlot) {
      super(player, CornerColor.YELLOW);
      this.mode = mode;
      this.shopId = shopId;
      this.productSlot = productSlot;
   }

   public ShopEditorGui(Player player) {
      this(player, Mode.SHOP_LIST, null, -1);
   }

   public static ShopEditorGui shopLayout(Player player, String shopId) {
      return new ShopEditorGui(player, Mode.SHOP_LAYOUT, shopId, -1);
   }

   public static ShopEditorGui productOptions(Player player, String shopId, int productSlot) {
      return new ShopEditorGui(player, Mode.PRODUCT_OPTIONS, shopId, productSlot);
   }

   public void openShopList() {
      this.editableSlots.clear();
      this.listSlots.clear();

      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, "#FFED6A&lShop Editor");

      List<String> shops = ShopYamlStore.listCategoryShops();
      int[] slots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      for (int i = 0; i < shops.size() && i < slots.length; i++) {
         String shop = shops.get(i);
         contents[slots[i]] = GuiItems.button(
            Material.CHEST,
            "#FFED6A&l" + shop,
            List.of(
               "#bdc8c9Edit products in this shop.",
               "#bdc8c9File: #ffed6a" + shop + ".yml",
               "",
               "#bbff6a? #bdc8c9Click: #bbff6aOpen"
            )
         );
         this.listSlots.add(slots[i]);
      }

      this.placeReturnButton(contents);
      this.placeHelpButton(
         contents,
         "#bbff6a? #bdc8c9Drag items into shop slots",
         "#bbff6a? #bdc8c9Right-click products for options"
      );
      this.finishAndOpen(contents);
   }

   public void openShopLayout() {
      this.layoutSize = ShopYamlStore.getShopSize(this.shopId);
      int backSlot = ShopYamlStore.getBackSlot(this.shopId);
      this.editableSlots.clear();
      this.listSlots.clear();

      String title = "#FFED6A&lShop: " + this.shopId;
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, title, CornerColor.fromDisplayText(title));

      Map<String, ShopYamlStore.ShopItemEntry> items = ShopYamlStore.loadItems(this.shopId);
      for (int slot = 0; slot < this.layoutSize; slot++) {
         if (slot == backSlot) {
            contents[slot] = GuiItems.button(
               Material.RED_STAINED_GLASS_PANE,
               "#FF6A6A&lBack Button",
               List.of("#bdc8c9Reserved shop back button slot.")
            );
            continue;
         }

         ShopYamlStore.ShopItemEntry entry = findEntryAtSlot(items, slot);
         if (entry != null) {
            contents[slot] = toDisplayItem(entry);
         }
         this.editableSlots.add(slot);
      }

      this.placeReturnButton(contents);
      contents[GuiLayout.CREATE_SLOT] = GuiItems.button(
         Material.DROPPER,
         "#FFED6A&lQuick Create",
         List.of(
            "#bdc8c9Drag an item from your inventory",
            "#bdc8c9into an empty shop slot.",
            "",
            "#bbff6a? #bdc8c9Drag & Drop: #bbff6aAdd product",
            "#bbff6a? #bdc8c9Right-Click product: #bbff6aOptions"
         )
      );
      this.placeHelpButton(
         contents,
         "#bbff6a? #bdc8c9Matches live shop layout",
         "#bbff6a? #bdc8c9Slot " + backSlot + " is reserved for back"
      );
      this.finishAndOpen(contents);
   }

   public void openProductOptions() {
      this.editableSlots.clear();
      this.listSlots.clear();

      ShopYamlStore.ShopItemEntry entry = ShopYamlStore.getItemBySlot(this.shopId, this.productSlot);
      if (entry == null) {
         this.player.sendMessage(LegacyColors.color("#ff6a6aNo product in that slot."));
         ShopEditorGui.shopLayout(this.player, this.shopId).openShopLayout();
         return;
      }

      String title = "#FFED6A&lProduct Options";
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_MEDIUM, title, CornerColor.fromDisplayText(title));

      contents[GuiLayout.OPTIONS_PREVIEW_SLOT] = toDisplayItem(entry);
      contents[GuiLayout.OPTIONS_PRIMARY_SLOT] = GuiItems.button(
         Material.GOLD_INGOT,
         "#FFED6A&lBuy Price",
         List.of(
            "#bdc8c9Set how much this product costs.",
            "",
            "#ffed6a? #bdc8c9Current: #ffed6a" + entry.price(),
            "",
            "#bbff6a? #bdc8c9Click: #bbff6aChange price"
         )
      );
      contents[GuiLayout.OPTIONS_SECONDARY_SLOT] = GuiItems.button(
         Material.COMMAND_BLOCK,
         "#FFED6A&lGive Command",
         List.of(
            "#bdc8c9Optional command instead of giving item.",
            "",
            "#ffed6a? #bdc8c9Current: #ffed6a" + (entry.giveCommand() == null ? "None" : entry.giveCommand()),
            "",
            "#bbff6a? #bdc8c9Click: #bbff6aEdit command"
         )
      );
      contents[GuiLayout.OPTIONS_DELETE_SLOT] = GuiItems.button(
         Material.BARRIER,
         "#FF6A6A&lDelete Product",
         List.of(
            "#bdc8c9Remove this product from the shop.",
            "",
            "#bbff6a? #bdc8c9Drop [Q]: #bbff6aDelete",
            "#bbff6a? #bdc8c9Click: #bbff6aDelete"
         )
      );
      this.placeReturnButton(contents);
      this.finishAndOpen(contents);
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
         java.util.ArrayList<String> lore = new java.util.ArrayList<>();
         lore.add(LegacyColors.color("#bdc8c9Slot: #ffed6a" + entry.slot()));
         lore.add(LegacyColors.color("#bdc8c9Price: #bbff6a" + entry.price()));
         if (!entry.enchantments().isEmpty()) {
            lore.add(LegacyColors.color("#bdc8c9Enchants: #ffed6a" + entry.enchantments().size()));
         }
         if (!entry.effects().isEmpty()) {
            lore.add(LegacyColors.color("#bdc8c9Effects: #ffed6a" + entry.effects().size()));
         }
         lore.add(
            entry.giveCommand() == null
               ? LegacyColors.color("#bdc8c9Drag to replace, right-click for options")
               : LegacyColors.color("#bdc8c9Command: #ffed6a" + entry.giveCommand())
         );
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
      if (!this.listSlots.contains(slot)) {
         return null;
      }
      int index = -1;
      int[] slots = EditorMenus.listContentSlots();
      for (int i = 0; i < slots.length; i++) {
         if (slots[i] == slot) {
            index = i;
            break;
         }
      }
      if (index < 0) {
         return null;
      }
      List<String> shops = ShopYamlStore.listCategoryShops();
      return index < shops.size() ? shops.get(index) : null;
   }

   public void refresh() {
      switch (this.mode) {
         case SHOP_LIST -> this.openShopList();
         case SHOP_LAYOUT -> this.openShopLayout();
         case PRODUCT_OPTIONS -> this.openProductOptions();
      }
   }
}
