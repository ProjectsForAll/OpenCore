package gg.drak.opendonut.shop.virtual;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.CornerColor;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.shop.ShopEditorGui;
import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.ChatColor;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class VirtualShopMenu extends AbstractInventoryGui {
   public enum ViewMode {
      NORMAL,
      EDIT_PRODUCTS,
      EDIT_ROTATION_SLOTS
   }

   public static final String KEY_PREV = "__prev__";
   public static final String KEY_NEXT = "__next__";
   public static final String KEY_BACK = "__back__";
   public static final String KEY_BALANCE = "__balance__";
   public static final String KEY_SELL_ALL = "__sell_all__";

   private final VirtualShop shop;
   private final int page;
   private final ViewMode viewMode;
   private final String rotationId;
   private final Set<Integer> productSlots = new HashSet<>();

   private VirtualShopMenu(Player player, VirtualShop shop, int page, ViewMode viewMode, String rotationId) {
      super(player, CornerColor.YELLOW);
      this.shop = shop;
      this.page = Math.max(1, page);
      this.viewMode = viewMode;
      this.rotationId = rotationId;
   }

   public static VirtualShopMenu open(Player player, VirtualShop shop, int page, ViewMode viewMode, String rotationId) {
      VirtualShopMenu menu = new VirtualShopMenu(player, shop, page, viewMode, rotationId);
      menu.render(true);
      return menu;
   }

   public void refreshInPlace() {
      this.render(false);
   }

   private void render(boolean reopen) {
      this.productSlots.clear();
      ShopLayoutConfig layout = VirtualShopRegistry.get().layout(this.shop.layoutForPage(this.page));
      String title = layout.title()
         .replace("%shop_name%", ChatColor.stripColor(LegacyColors.color(this.shop.name())))
         .replace("%page%", String.valueOf(this.page))
         .replace("%pages%", String.valueOf(this.shop.pages()));
      if (this.viewMode == ViewMode.EDIT_PRODUCTS) {
         title = "&8Shop → " + ChatColor.stripColor(LegacyColors.color(this.shop.name()))
            + " (" + this.page + "/" + this.shop.pages() + ")";
      }
      ItemStack[] contents = this.beginPlain(GuiLayout.SIZE_LARGE, title);
      ItemStack gray = GuiItems.fillerHidden(Material.GRAY_STAINED_GLASS_PANE);
      ItemStack black = GuiItems.fillerHidden(Material.BLACK_STAINED_GLASS_PANE);
      for (int slot = 0; slot < 45; slot++) {
         contents[slot] = gray.clone();
      }
      for (int slot = 45; slot < 54; slot++) {
         contents[slot] = black.clone();
      }

      ShopRotation rotation = this.rotationId == null ? null : this.shop.rotation(this.rotationId);
      for (int slot = 0; slot < VirtualShop.PRODUCT_SLOTS; slot++) {
         this.productSlots.add(slot);
         if (this.viewMode == ViewMode.EDIT_ROTATION_SLOTS && rotation != null) {
            contents[slot] = this.rotationSlotItem(rotation, slot);
            continue;
         }
         VirtualProduct product = this.shop.productAt(this.page, slot);
         if (product == null && this.viewMode == ViewMode.NORMAL) {
            product = RotationScheduler.get().rotatingProductAt(this.shop, this.page, slot);
         }
         if (product != null) {
            contents[slot] = this.viewMode == ViewMode.EDIT_PRODUCTS
               ? editorProductItem(product)
               : liveProductItem(this.player, this.shop, product);
         } else if (this.viewMode == ViewMode.EDIT_PRODUCTS) {
            contents[slot] = GuiItems.editorButton(
               Material.LIME_STAINED_GLASS_PANE,
               "#55FF55Free Slot",
               List.of("#AAAAAADrag and drop an item onto this", "#AAAAAAicon to create a new product from it.")
            );
         }
      }

      if (this.page > 1) {
         contents[layout.previousSlot()] = GuiItems.editorButton(layout.previousPage(), "#FFFFFFPrevious Page", List.of("#AAAAAAPage " + (this.page - 1)));
         this.bindSlot(layout.previousSlot(), KEY_PREV);
      }
      if (this.page < this.shop.pages()) {
         contents[layout.nextSlot()] = GuiItems.editorButton(layout.nextPage(), "#FFFFFFNext Page", List.of("#AAAAAAPage " + (this.page + 1)));
         this.bindSlot(layout.nextSlot(), KEY_NEXT);
      }
      contents[layout.backSlot()] = GuiItems.editorButton(
         this.viewMode == ViewMode.NORMAL ? layout.back() : Material.ENDER_EYE,
         this.viewMode == ViewMode.NORMAL ? "#55FF55Back to Shops" : "#FFAA00Back to Shops",
         List.of("#AAAAAAReturn to the previous menu.")
      );
      this.bindSlot(layout.backSlot(), KEY_BACK);

      if (this.viewMode == ViewMode.NORMAL) {
         contents[layout.balanceSlot()] = GuiItems.editorButton(
            layout.balance(),
            "#7cf1de BALANCE",
            List.of("#FFFFFF" + ShopTransactionService.balanceText(this.player, this.shop.defaultCurrency()))
         );
         this.bindSlot(layout.balanceSlot(), KEY_BALANCE);
         if (this.shop.selling()) {
            contents[layout.sellAllSlot()] = GuiItems.editorButton(
               layout.sellAll(),
               "#ebd12a SELL ALL",
               List.of("#AAAAAASell all matching items", "#AAAAAAfrom your inventory.")
            );
            this.bindSlot(layout.sellAllSlot(), KEY_SELL_ALL);
         }
      }
      this.finishAndOpen(contents, reopen);
   }

   private ItemStack rotationSlotItem(ShopRotation rotation, int slot) {
      List<Integer> selected = rotation.slotsForPage(this.page);
      if (selected.contains(slot)) {
         return GuiItems.editorButton(
            Material.CYAN_STAINED_GLASS_PANE,
            "#55FFFFRotation Slot",
            List.of("#AAAAAAClick to remove this slot", "#AAAAAAfrom the rotation.")
         );
      }
      for (ShopRotation other : this.shop.rotations().values()) {
         if (other != rotation && other.slotsForPage(this.page).contains(slot)) {
            return GuiItems.editorButton(
               Material.RED_STAINED_GLASS_PANE,
               "#FF5555Other Rotation",
               List.of("#AAAAAAUsed by #FFFFFF" + other.id())
            );
         }
      }
      return GuiItems.editorButton(
         Material.LIME_STAINED_GLASS_PANE,
         "#55FF55Free Rotation Slot",
         List.of("#AAAAAAClick to add this slot", "#AAAAAAto the rotation.")
      );
   }

   public static ItemStack editorProductItem(VirtualProduct product) {
      ItemStack icon = product.createIcon();
      ItemMeta meta = icon.getItemMeta();
      if (meta != null) {
         ArrayList<String> lore = new ArrayList<>();
         lore.add(LegacyColors.color("#AAAAAAHandler: #FFFFFF" + product.type().name()));
         lore.add(LegacyColors.color("#AAAAAAPrice Type: #FFFFFF" + product.pricing().type().name()));
         lore.add(LegacyColors.color("#AAAAAABuy Price: #55FF55" + formatPrice(product, true)));
         lore.add(LegacyColors.color("#AAAAAASell Price: #FFFFFF" + formatPrice(product, false)));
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

   public static ItemStack liveProductItem(Player player, VirtualShop shop, VirtualProduct product) {
      ItemStack icon = product.createIcon();
      ShopRuntimeState.ProductState state = VirtualShopRegistry.get().state().product(product.uuid());
      ShopTransactionService.refreshProductState(product, state);
      ItemMeta meta = icon.getItemMeta();
      if (meta != null) {
         ArrayList<String> lore = meta.hasLore() && meta.getLore() != null ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
         lore.removeIf(line -> line != null && (line.contains("Buy") || line.contains("Sell") || line.contains("%price%")));
         lore.add(LegacyColors.color("#AAAAAABuy: #55FF55" + formatLive(product, true)));
         if (shop.selling() && product.pricing().canSell()) {
            lore.add(LegacyColors.color("#AAAAAASell: #FFAA00" + formatLive(product, false)));
         }
         String gate = ShopTransactionService.gateReason(player, shop, product, true);
         if (gate != null) {
            lore.add(LegacyColors.color("#FF5555Unavailable"));
         }
         meta.setLore(lore);
         icon.setItemMeta(meta);
      }
      return icon;
   }

   private static String formatPrice(VirtualProduct product, boolean buy) {
      double value = buy ? product.pricing().buy() : product.pricing().sell();
      if (value < 0.0D) {
         return "N/A";
      }
      return ShopTransactionService.format(product.currency(), value);
   }

   private static String formatLive(VirtualProduct product, boolean buy) {
      ShopRuntimeState.ProductState state = VirtualShopRegistry.get().state().product(product.uuid());
      ShopTransactionService.refreshProductState(product, state);
      double value = buy ? product.pricing().currentBuy(state) : product.pricing().currentSell(state);
      if ((buy && !product.pricing().canBuy()) || (!buy && !product.pricing().canSell())) {
         return "N/A";
      }
      return ShopTransactionService.format(product.currency(), value);
   }

   public VirtualShop getShop() {
      return this.shop;
   }

   public int getPage() {
      return this.page;
   }

   public ViewMode getViewMode() {
      return this.viewMode;
   }

   public String getRotationId() {
      return this.rotationId;
   }

   public boolean isProductSlot(int slot) {
      return this.productSlots.contains(slot);
   }

   public void openBack() {
      if (this.viewMode == ViewMode.EDIT_ROTATION_SLOTS) {
         ShopEditorGui.rotationOptions(this.player, this.shop.shopId(), this.rotationId).openRotationOptions();
         return;
      }
      if (this.viewMode == ViewMode.EDIT_PRODUCTS) {
         ShopEditorGui.shopOptions(this.player, this.shop.shopId()).openShopOptions();
         return;
      }
      CentralShopMenu.open(this.player);
   }
}
