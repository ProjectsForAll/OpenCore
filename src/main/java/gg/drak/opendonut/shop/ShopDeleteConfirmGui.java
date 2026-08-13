package gg.drak.opendonut.shop;

import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.util.LegacyColors;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public final class ShopDeleteConfirmGui implements InventoryHolder {
   public static final int SLOT_CANCEL = 0;
   public static final int SLOT_ACCEPT = 4;

   private final Player player;
   private final String shopId;
   private final Inventory inventory;

   public ShopDeleteConfirmGui(Player player, String shopId) {
      this.player = player;
      this.shopId = shopId;
      this.inventory = Bukkit.createInventory(this, InventoryType.HOPPER, LegacyColors.color("&0Are you sure?"));
      this.inventory.setItem(
         SLOT_CANCEL,
         GuiItems.editorButton(
            Material.RED_STAINED_GLASS_PANE,
            "#FF5555&lCancel",
            List.of("#AAAAAAReturn to shop settings.")
         )
      );
      this.inventory.setItem(
         2,
         GuiItems.editorButton(
            Material.CHEST,
            "#FFAA00" + shopId,
            List.of("#AAAAAAPermanently delete this shop.")
         )
      );
      this.inventory.setItem(
         SLOT_ACCEPT,
         GuiItems.editorButton(
            Material.LIME_STAINED_GLASS_PANE,
            "#55FF55&lAccept",
            List.of("#AAAAAADelete shop and all products.")
         )
      );
   }

   public void open() {
      this.player.openInventory(this.inventory);
   }

   public String getShopId() {
      return this.shopId;
   }

   public Player getPlayer() {
      return this.player;
   }

   @Override
   public Inventory getInventory() {
      return this.inventory;
   }
}
