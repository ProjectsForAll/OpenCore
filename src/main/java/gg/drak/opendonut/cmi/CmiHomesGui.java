package gg.drak.opendonut.cmi;

import gg.drak.opendonut.util.LegacyColors;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import skido.KoOKKo0K;

public final class CmiHomesGui implements InventoryHolder {
   private final Player viewer;
   private final String targetName;
   private final Inventory inventory;
   private final Map<Integer, CmiHome> homeSlots = new HashMap<>();

   public CmiHomesGui(Player viewer, String targetName, List<CmiHome> homes) {
      this.viewer = viewer;
      this.targetName = targetName;
      String title = LegacyColors.color("#37A2FFCMI Homes: #FFFFFF" + targetName);
      this.inventory = Bukkit.createInventory(this, 54, title);
      populate(homes);
   }

   public void open() {
      viewer.openInventory(inventory);
   }

   public CmiHome getHomeAtSlot(int slot) {
      return homeSlots.get(slot);
   }

   private void populate(List<CmiHome> homes) {
      inventory.clear();
      homeSlots.clear();

      if (homes.isEmpty()) {
         ItemStack empty = new ItemStack(Material.BARRIER);
         ItemMeta meta = empty.getItemMeta();
         if (meta != null) {
            meta.setDisplayName(LegacyColors.color("#FF5555No CMI homes"));
            meta.setLore(List.of(
               LegacyColors.color("#AAAAAA" + targetName + " has no homes in the CMI database.")
            ));
            empty.setItemMeta(meta);
         }
         inventory.setItem(22, empty);
         return;
      }

      int slot = 0;
      for (CmiHome home : homes) {
         if (slot >= 45) {
            break;
         }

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

         inventory.setItem(slot, item);
         homeSlots.put(slot, home);
         slot++;
      }
   }

   private static String formatCoord(double value) {
      if (Math.rint(value) == value) {
         return String.valueOf((long) value);
      }
      return String.format("%.2f", value);
   }

   @Override
   public Inventory getInventory() {
      return inventory;
   }
}
