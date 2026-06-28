package gg.drak.opendonut.gui;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

public final class GuiLayout {
   public static final int SIZE_SMALL = 27;
   public static final int SIZE_MEDIUM = 36;
   public static final int SIZE_LARGE = 54;

   public static final int RETURN_SLOT = 40;
   public static final int CREATE_SLOT = 42;
   public static final int HELP_SLOT = 44;

   public static final int OPTIONS_PREVIEW_SLOT = 13;
   public static final int OPTIONS_PRIMARY_SLOT = 11;
   public static final int OPTIONS_SECONDARY_SLOT = 15;
   public static final int OPTIONS_DELETE_SLOT = 22;
   public static final int OPTIONS_RETURN_SLOT = 31;

   public static final int PAGE_PREV_SLOT = 45;
   public static final int PAGE_NEXT_SLOT = 53;

   private GuiLayout() {
   }

   public static int[] listContentSlots() {
      int[] slots = new int[34];
      for (int i = 0; i < slots.length; i++) {
         slots[i] = 10 + i;
      }
      return slots;
   }

   public static int[] cornerSlots(int size) {
      int lastRowStart = size - 9;
      return new int[] {0, 8, lastRowStart, size - 1};
   }

   /**
    * Creates an empty contents array with only the four corner slots filled.
    * All other slots remain {@code null} (air when applied to an inventory).
    */
   public static ItemStack[] createShell(int size, CornerColor cornerColor) {
      ItemStack[] contents = new ItemStack[size];
      fillCorners(contents, size, cornerColor);
      return contents;
   }

   public static void fillCorners(ItemStack[] contents, int size, CornerColor cornerColor) {
      ItemStack corner = GuiItems.cornerPane(cornerColor);
      for (int slot : cornerSlots(size)) {
         if (slot >= 0 && slot < contents.length) {
            contents[slot] = corner.clone();
         }
      }
   }

   public static void applyPagination(ItemStack[] contents, int page, int totalEntries, int perPage, Runnable bindPrev, Runnable bindNext) {
      int totalPages = Math.max(1, (int) Math.ceil(totalEntries / (double) perPage));
      if (page > 0) {
         contents[PAGE_PREV_SLOT] = GuiItems.button(
            Material.ARROW,
            "#FFED6APrevious Page",
            java.util.List.of("#bdc8c9Page " + page)
         );
         bindPrev.run();
      }
      if (page + 1 < totalPages) {
         contents[PAGE_NEXT_SLOT] = GuiItems.button(
            Material.ARROW,
            "#FFED6ANext Page",
            java.util.List.of("#bdc8c9Page " + (page + 2))
         );
         bindNext.run();
      }
   }
}
