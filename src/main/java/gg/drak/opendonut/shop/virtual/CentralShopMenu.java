package gg.drak.opendonut.shop.virtual;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.CornerColor;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class CentralShopMenu extends AbstractInventoryGui {
   private CentralShopMenu(Player player) {
      super(player, CornerColor.fromDisplayText("Shop"));
   }

   public static void open(Player player) {
      new CentralShopMenu(player).render();
   }

   public static void openShop(Player player, VirtualShop shop, int page) {
      if (shop.permissionRequired() && !player.hasPermission(shop.permissionNode())) {
         player.sendMessage(LegacyColors.color("#FF5555You don't have permission to use this shop."));
         return;
      }
      VirtualShopMenu.open(player, shop, page, VirtualShopMenu.ViewMode.NORMAL, null);
   }

   private void render() {
      YamlConfiguration main = VirtualShopStore.loadMainMenu();
      String title = main.getString("title", "&8Shop");
      int size = main.getInt("size", 27);
      if (size != 27 && size != 36 && size != 54) {
         size = 27;
      }
      ItemStack[] contents = this.beginShell(size, title);
      for (VirtualShop shop : VirtualShopRegistry.get().listedShops()) {
         for (int slot : shop.menuSlots()) {
            if (slot < 0 || slot >= contents.length) {
               continue;
            }
            ArrayList<String> lore = new ArrayList<>(shop.description());
            lore.add("");
            lore.add("#FFAA00▶ #AAAAAAClick to open");
            contents[slot] = GuiItems.editorButton(shop.icon(), shop.name(), lore);
            this.bindSlot(slot, shop.shopId());
         }
      }
      this.finishAndOpen(contents);
   }

   public String shopIdAt(int slot) {
      return this.getKeyAtSlot(slot);
   }
}
