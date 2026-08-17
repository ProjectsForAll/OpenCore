package gg.drak.opendonut.shop.virtual;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class BuyAmountGui extends AbstractInventoryGui {
   public static final int SLOT_MINUS_10 = 11;
   public static final int SLOT_MINUS_1 = 12;
   public static final int SLOT_ITEM = 13;
   public static final int SLOT_PLUS_1 = 14;
   public static final int SLOT_PLUS_10 = 15;
   public static final int SLOT_CANCEL = 18;
   public static final int SLOT_CONFIRM = 22;

   private final VirtualShop shop;
   private final String productKey;
   private final int page;
   private int amount;

   public BuyAmountGui(Player player, VirtualShop shop, VirtualProduct product) {
      this(player, shop, product, product.page());
   }

   public BuyAmountGui(Player player, VirtualShop shop, VirtualProduct product, int page) {
      super(GuiConfig.builder(player).cornerColorFromTitle(shop.name()).build());
      this.shop = shop;
      this.productKey = product.key();
      this.page = Math.max(1, page);
      // A product's amount is the quantity in one purchase, not the initial
      // number of purchases selected in this screen.
      this.amount = 1;
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_SMALL, "&0Buy " + product.key());
      this.inventory.setContents(contents);
      this.render();
   }

   public void open() {
      this.player.openInventory(this.inventory);
   }

   public void render() {
      VirtualProduct product = this.shop.product(this.productKey);
      if (product == null) {
         this.player.closeInventory();
         return;
      }
      ShopRuntimeState.ProductState state = VirtualShopRegistry.get().state().product(product.uuid());
      ShopTransactionService.refreshProductState(product, state);
      double unit = product.pricing().currentBuy(state);
      ItemStack[] contents = this.inventory.getContents();
      contents[SLOT_MINUS_10] = GuiItems.editorButton(Material.RED_STAINED_GLASS_PANE, "#FF5555-10", List.of());
      contents[SLOT_MINUS_1] = GuiItems.editorButton(Material.RED_STAINED_GLASS_PANE, "#FF5555-1", List.of());
      ItemStack preview = product.createIcon();
      preview.setAmount(Math.min(preview.getMaxStackSize(), this.amount));
      contents[SLOT_ITEM] = GuiItems.editorButton(
         preview.getType(),
         product.displayName() == null ? "#FFFFFF" + product.key() : product.displayName(),
         List.of(
            "#AAAAAAAmount: #FFFFFF" + this.amount,
            "#AAAAAAUnit: #55FF55" + ShopTransactionService.format(product.currency(), unit),
            "#AAAAAATotal: #55FF55" + ShopTransactionService.format(product.currency(), unit * this.amount)
         )
      );
      contents[SLOT_PLUS_1] = GuiItems.editorButton(Material.LIME_STAINED_GLASS_PANE, "#55FF55+1", List.of());
      contents[SLOT_PLUS_10] = GuiItems.editorButton(Material.LIME_STAINED_GLASS_PANE, "#55FF55+10", List.of());
      contents[SLOT_CANCEL] = GuiItems.editorButton(Material.BARRIER, "#FF5555Cancel", List.of("#AAAAAABack to shop"));
      contents[SLOT_CONFIRM] = GuiItems.editorButton(
         Material.EMERALD,
         "#55FF55Confirm",
         List.of("#AAAAAAPay #55FF55" + ShopTransactionService.format(product.currency(), unit * this.amount))
      );
      this.inventory.setContents(contents);
   }

   public void adjust(int delta) {
      this.amount = Math.max(1, Math.min(2304, this.amount + delta));
      this.render();
   }

   public VirtualShop getShop() {
      return this.shop;
   }

   public VirtualProduct getProduct() {
      return this.shop.product(this.productKey);
   }

   public int getAmount() {
      return this.amount;
   }

   public int getPage() {
      return this.page;
   }
}
