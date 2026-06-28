package gg.drak.opendonut.gui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

public final class GuiLayout {
   public static final int SIZE_SMALL = 27;
   public static final int SIZE_MEDIUM = 36;
   public static final int SIZE_LARGE = 54;

   public static final int CREATE_SLOT = 42;
   public static final int HELP_SLOT = 44;

   public static final int OPTIONS_PREVIEW_SLOT = 13;
   public static final int OPTIONS_PRIMARY_SLOT = 11;
   public static final int OPTIONS_SECONDARY_SLOT = 15;
   public static final int OPTIONS_DELETE_SLOT = 22;

   /** @deprecated Use {@link #defaultBackSlot(int)} instead. */
   @Deprecated
   public static final int RETURN_SLOT = defaultBackSlot(SIZE_LARGE);
   /** @deprecated Use {@link #defaultBackSlot(int)} instead. */
   @Deprecated
   public static final int OPTIONS_RETURN_SLOT = defaultBackSlot(SIZE_MEDIUM);
   /** @deprecated Use {@link #pagePrevSlot(int)} with {@link #defaultBackSlot(int)} instead. */
   @Deprecated
   public static final int PAGE_PREV_SLOT = pagePrevSlot(RETURN_SLOT);
   /** @deprecated Use {@link #pageNextSlot(int)} with {@link #defaultBackSlot(int)} instead. */
   @Deprecated
   public static final int PAGE_NEXT_SLOT = pageNextSlot(RETURN_SLOT);

   private GuiLayout() {
   }

   /** Center of the bottom row (column 5, index 4). */
   public static int defaultBackSlot(int size) {
      return size - 5;
   }

   public static int pagePrevSlot(int backSlot) {
      return backSlot - 1;
   }

   public static int pageNextSlot(int backSlot) {
      return backSlot + 1;
   }

   /** Top-center slot (column 5, index 4). */
   public static int defaultBalanceSlot(int size) {
      return 4;
   }

   public static int[] listContentSlots() {
      return listContentSlots(SIZE_LARGE);
   }

   /** Inner content slots excluding the outer border ring and bottom navigation row. */
   public static int[] listContentSlots(int size) {
      int rows = size / 9;
      int lastRow = rows - 1;
      List<Integer> slots = new ArrayList<>();
      for (int row = 1; row < lastRow; row++) {
         for (int col = 1; col <= 7; col++) {
            slots.add(row * 9 + col);
         }
      }
      return slots.stream().mapToInt(Integer::intValue).toArray();
   }

   public static int[] cornerSlots(int size) {
      int lastRowStart = size - 9;
      return new int[] {0, 8, lastRowStart, size - 1};
   }

   public static ItemStack[] createShell(int size, CornerColor cornerColor) {
      ItemStack[] contents = new ItemStack[size];
      fillShell(contents, size, cornerColor);
      return contents;
   }

   /**
    * Fills the outer edge with black stained glass, corners with the themed color,
    * and leaves the interior slots empty (air).
    */
   public static void fillShell(ItemStack[] contents, int size, CornerColor cornerColor) {
      ItemStack border = GuiItems.filler(Material.BLACK_STAINED_GLASS_PANE);
      ItemStack corner = GuiItems.cornerPane(cornerColor);
      Set<Integer> cornerSet = new HashSet<>();
      for (int slot : cornerSlots(size)) {
         cornerSet.add(slot);
      }

      int rows = size / 9;
      int lastRow = rows - 1;
      for (int slot = 0; slot < size && slot < contents.length; slot++) {
         if (cornerSet.contains(slot)) {
            contents[slot] = corner.clone();
            continue;
         }
         int row = slot / 9;
         int col = slot % 9;
         if (row == 0 || row == lastRow || col == 0 || col == 8) {
            contents[slot] = border.clone();
         }
      }
   }

   /**
    * @deprecated Use {@link #fillShell(ItemStack[], int, CornerColor)} instead.
    */
   @Deprecated
   public static void fillCorners(ItemStack[] contents, int size, CornerColor cornerColor) {
      fillShell(contents, size, cornerColor);
   }
}
