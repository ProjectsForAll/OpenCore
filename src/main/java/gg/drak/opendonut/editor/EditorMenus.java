package gg.drak.opendonut.editor;

import gg.drak.opendonut.gui.CornerColor;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/**
 * Legacy editor slot constants and item helpers.
 * Layout and corner styling are delegated to {@link gg.drak.opendonut.gui}.
 */
public final class EditorMenus {
   public static final int SIZE_SMALL = GuiLayout.SIZE_SMALL;
   public static final int SIZE_LARGE = GuiLayout.SIZE_LARGE;
   public static final int SIZE_OPTIONS = GuiLayout.SIZE_MEDIUM;

   /** @deprecated Use {@link GuiLayout#defaultBackSlot(int)} instead. */
   @Deprecated
   public static final int RETURN_SLOT = GuiLayout.RETURN_SLOT;
   public static final int CREATE_SLOT = GuiLayout.CREATE_SLOT;
   public static final int HELP_SLOT = GuiLayout.HELP_SLOT;

   public static final int OPTIONS_PREVIEW_SLOT = GuiLayout.OPTIONS_PREVIEW_SLOT;
   public static final int OPTIONS_PRIMARY_SLOT = GuiLayout.OPTIONS_PRIMARY_SLOT;
   public static final int OPTIONS_SECONDARY_SLOT = GuiLayout.OPTIONS_SECONDARY_SLOT;
   public static final int OPTIONS_DELETE_SLOT = GuiLayout.OPTIONS_DELETE_SLOT;
   /** @deprecated Use {@link GuiLayout#defaultBackSlot(int)} instead. */
   @Deprecated
   public static final int OPTIONS_RETURN_SLOT = GuiLayout.OPTIONS_RETURN_SLOT;

   private EditorMenus() {
   }

   public static int returnSlot(int size) {
      return GuiLayout.defaultBackSlot(size);
   }

   public static int[] listContentSlots() {
      return GuiLayout.listContentSlots();
   }

   public static int[] listContentSlots(int size) {
      return GuiLayout.listContentSlots(size);
   }

   /**
    * @deprecated Use {@link GuiLayout#fillShell(ItemStack[], int, CornerColor)} instead.
    */
   @Deprecated
   public static void fillBorder(ItemStack[] contents, int size, ItemStack filler) {
      GuiLayout.fillShell(contents, size, CornerColor.YELLOW);
   }

   public static ItemStack filler(Material material) {
      return GuiItems.filler(material);
   }

   public static ItemStack button(Material material, String name, List<String> lore) {
      return GuiItems.button(material, name, lore);
   }

   public static ItemStack returnButton() {
      return GuiItems.returnButton();
   }

   public static ItemStack helpButton(String... lines) {
      return GuiItems.helpButton(lines);
   }

   public static ItemStack createButton(String title, String... lines) {
      return GuiItems.createButton(title, lines);
   }
}
