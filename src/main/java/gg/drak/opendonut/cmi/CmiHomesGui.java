package gg.drak.opendonut.cmi;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.util.LegacyColors;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class CmiHomesGui extends AbstractInventoryGui {
   private final String targetName;
   private final Map<Integer, CmiHome> homeSlots = new HashMap<>();

   public CmiHomesGui(Player viewer, String targetName, List<CmiHome> homes) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle("#37A2FFCMI Homes").build());
      this.targetName = targetName;
      this.populate(homes);
   }

   public void open() {
      this.player.openInventory(this.inventory);
   }

   public CmiHome getHomeAtSlot(int slot) {
      return this.homeSlots.get(slot);
   }

   private void populate(List<CmiHome> homes) {
      this.homeSlots.clear();
      String title = "#37A2FFCMI Homes: #FFFFFF" + this.targetName;
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, title);

      if (homes.isEmpty()) {
         ItemStack empty = new ItemStack(Material.BARRIER);
         ItemMeta meta = empty.getItemMeta();
         if (meta != null) {
            meta.setDisplayName(LegacyColors.color("#FF5555No CMI homes"));
            meta.setLore(List.of(
               LegacyColors.color("#AAAAAA" + this.targetName + " has no homes in the CMI database.")
            ));
            empty.setItemMeta(meta);
         }
         contents[22] = empty;
         this.inventory.setContents(contents);
         return;
      }

      int[] contentSlots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      for (int i = 0; i < homes.size() && i < contentSlots.length; i++) {
         CmiHome home = homes.get(i);
         int slot = contentSlots[i];

         Material material = home.isBedHome() ? Material.RED_BED : Material.LIGHT_BLUE_BED;
         ItemStack item = new ItemStack(material);
         ItemMeta meta = item.getItemMeta();
         if (meta != null) {
            String displayName = home.isBedHome()
               ? LegacyColors.color("#FF5555Bed Home")
               : LegacyColors.color("#37A2FF" + home.name());
            meta.setDisplayName(displayName);
            meta.setLore(List.of(
               LegacyColors.color("#AAAAAAWorld: #FFFFFF" + home.worldName()),
               LegacyColors.color("#AAAAAAX: #FFFFFF" + formatCoord(home.x())),
               LegacyColors.color("#AAAAAAY: #FFFFFF" + formatCoord(home.y())),
               LegacyColors.color("#AAAAAAZ: #FFFFFF" + formatCoord(home.z())),
               "",
               LegacyColors.color("#00FC88Click #FFFFFF→ teleport here")
            ));
            item.setItemMeta(meta);
         }

         contents[slot] = item;
         this.homeSlots.put(slot, home);
      }

      this.inventory.setContents(contents);
   }

   private static String formatCoord(double value) {
      return String.format("%.1f", value);
   }
}
