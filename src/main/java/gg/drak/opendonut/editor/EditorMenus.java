package gg.drak.opendonut.editor;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import skido.KoOKKo0K;

public final class EditorMenus {
   public static final int SIZE_LARGE = 54;
   public static final int SIZE_OPTIONS = 36;

   public static final int RETURN_SLOT = 40;
   public static final int CREATE_SLOT = 42;
   public static final int HELP_SLOT = 44;

   public static final int OPTIONS_PREVIEW_SLOT = 13;
   public static final int OPTIONS_PRIMARY_SLOT = 11;
   public static final int OPTIONS_SECONDARY_SLOT = 15;
   public static final int OPTIONS_DELETE_SLOT = 22;
   public static final int OPTIONS_RETURN_SLOT = 31;

   private EditorMenus() {
   }

   public static int[] listContentSlots() {
      int[] slots = new int[34];
      for (int i = 0; i < slots.length; i++) {
         slots[i] = 10 + i;
      }
      return slots;
   }

   public static void fillBorder(ItemStack[] contents, int size, ItemStack filler) {
      int rows = size / 9;
      for (int slot = 0; slot < size; slot++) {
         if (contents[slot] != null) {
            continue;
         }
         int row = slot / 9;
         int col = slot % 9;
         if (row == 0 || row == rows - 1 || col == 0 || col == 8) {
            contents[slot] = filler.clone();
         }
      }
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

   public static ItemStack returnButton() {
      return button(
         Material.ARROW,
         "#FFED6A&lBack",
         List.of(
            "#bdc8c9Return to the previous menu.",
            "",
            "#bbff6a? #bdc8c9Click: #bbff6aBack"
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
