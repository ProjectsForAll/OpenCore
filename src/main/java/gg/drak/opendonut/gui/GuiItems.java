package gg.drak.opendonut.gui;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class GuiItems {
   private GuiItems() {
   }

   public static ItemStack cornerPane(CornerColor color) {
      return filler(color.paneMaterial());
   }

   public static ItemStack filler(Material material) {
      ItemStack item = new ItemStack(material);
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(" ");
         item.setItemMeta(meta);
      }
      return item;
   }

   public static ItemStack fillerHidden(Material material) {
      ItemStack item = filler(material);
      item.editMeta(meta -> meta.setHideTooltip(true));
      return item;
   }

   public static ItemStack button(Material material, String name, List<String> lore) {
      ItemStack item = new ItemStack(material);
      ItemMeta meta = item.getItemMeta();
      if (meta != null) {
         meta.setDisplayName(LegacyColors.color(name));
         if (lore != null && !lore.isEmpty()) {
            ArrayList<String> colored = new ArrayList<>(lore.size());
            for (String line : lore) {
               colored.add(LegacyColors.color(line));
            }
            meta.setLore(colored);
         }
         item.setItemMeta(meta);
      }
      return item;
   }

   public static ItemStack editorButton(Material material, String name, List<String> lore) {
      ItemStack item = button(material, name, lore);
      item.editMeta(meta -> meta.addItemFlags(ItemFlag.values()));
      return item;
   }

   public static ItemStack returnButton() {
      return button(
         Material.OAK_DOOR,
         "#FFED6A&lBack",
         List.of(
            "#bdc8c9Return to the previous menu.",
            "",
            "#bdc8c9Click: #bbff6aBack"
         )
      );
   }

   public static ItemStack pagePreviousButton(int displayPage) {
      return button(
         Material.OAK_BUTTON,
         "#FFED6APrevious Page",
         List.of("#bdc8c9Page " + displayPage)
      );
   }

   public static ItemStack pageNextButton(int displayPage) {
      return button(
         Material.OAK_BUTTON,
         "#FFED6ANext Page",
         List.of("#bdc8c9Page " + displayPage)
      );
   }

   public static ItemStack balanceButton(String formattedBalance) {
      return button(
         Material.GOLD_NUGGET,
         "#FFD700&lYour Credits",
         List.of("#AAAAAABalance: #FFD700" + formattedBalance)
      );
   }

   public static ItemStack crateInfoButton() {
      return button(
         Material.BOOK,
         "#FFED6A&lCrate Info",
         List.of(
            "#AAAAAAIf you have a key, you can choose",
            "#AAAAAAan item you want from this crate!"
         )
      );
   }

   public static ItemStack helpButton(String... lines) {
      ArrayList<String> lore = new ArrayList<>();
      lore.add("#bdc8c9Drag items from your inventory");
      lore.add("#bdc8c9into editable slots to set them.");
      lore.add("");
      for (String line : lines) {
         lore.add(line);
      }
      return button(Material.BOOK, "#FFED6A&lHelp", lore);
   }

   public static ItemStack createButton(String title, String... lines) {
      ArrayList<String> lore = new ArrayList<>();
      for (String line : lines) {
         lore.add(line);
      }
      return button(Material.LIME_STAINED_GLASS_PANE, title, lore);
   }
}
