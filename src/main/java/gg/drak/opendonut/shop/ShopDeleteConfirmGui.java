package gg.drak.opendonut.shop;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class ShopDeleteConfirmGui extends AbstractInventoryGui {
   public static final int SLOT_CANCEL = 11;
   public static final int SLOT_ACCEPT = 15;

   private final String shopId;

   public ShopDeleteConfirmGui(Player player, String shopId) {
      super(GuiConfig.builder(player).cornerColorFromTitle("#FF5555Confirm Delete").build());
      this.shopId = shopId;
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_SMALL, "&0Are you sure?");
      contents[SLOT_CANCEL] = GuiItems.editorButton(
         Material.RED_STAINED_GLASS_PANE,
         "#FF5555&lCancel",
         List.of("#AAAAAAReturn to shop settings.")
      );
      contents[13] = GuiItems.editorButton(
         Material.CHEST,
         "#FFAA00" + shopId,
         List.of("#AAAAAAPermanently delete this shop.")
      );
      contents[SLOT_ACCEPT] = GuiItems.editorButton(
         Material.LIME_STAINED_GLASS_PANE,
         "#55FF55&lAccept",
         List.of("#AAAAAADelete shop and all products.")
      );
      this.inventory.setContents(contents);
   }

   public void open() {
      this.player.openInventory(this.inventory);
   }

   public String getShopId() {
      return this.shopId;
   }
}
