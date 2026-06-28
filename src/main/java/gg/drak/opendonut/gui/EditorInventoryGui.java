package gg.drak.opendonut.gui;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Editor-style GUI with standard navigation slots and list pagination helpers.
 */
public abstract class EditorInventoryGui extends AbstractInventoryGui {
   protected static final int PER_PAGE = GuiLayout.listContentSlots().length;

   protected EditorInventoryGui(Player player, CornerColor cornerColor) {
      super(player, cornerColor);
   }

   protected EditorInventoryGui(GuiConfig config) {
      super(config);
   }

   protected void placeReturnButton(ItemStack[] contents) {
      contents[GuiLayout.RETURN_SLOT] = GuiItems.returnButton();
   }

   protected void placeReturnButton(ItemStack[] contents, String slotKey) {
      contents[GuiLayout.RETURN_SLOT] = GuiItems.returnButton();
      this.bindSlot(GuiLayout.RETURN_SLOT, slotKey);
   }

   protected void placeHelpButton(ItemStack[] contents, String... lines) {
      contents[GuiLayout.HELP_SLOT] = GuiItems.helpButton(lines);
   }

   protected void placeCreateButton(ItemStack[] contents, String title, String slotKey, String... lines) {
      contents[GuiLayout.CREATE_SLOT] = GuiItems.createButton(title, lines);
      this.bindSlot(GuiLayout.CREATE_SLOT, slotKey);
   }

   protected void placePagination(ItemStack[] contents, int page, int totalEntries) {
      this.placePagination(contents, page, totalEntries, "__page");
   }

   protected void placePagination(ItemStack[] contents, int page, int totalEntries, String prefix) {
      int totalPages = Math.max(1, (int) Math.ceil(totalEntries / (double) PER_PAGE));
      if (page > 0) {
         contents[GuiLayout.PAGE_PREV_SLOT] = GuiItems.button(
            org.bukkit.Material.ARROW,
            "#FFED6APrevious Page",
            java.util.List.of("#bdc8c9Page " + page)
         );
         this.bindSlot(GuiLayout.PAGE_PREV_SLOT, prefix + "prev");
      }
      if (page + 1 < totalPages) {
         contents[GuiLayout.PAGE_NEXT_SLOT] = GuiItems.button(
            org.bukkit.Material.ARROW,
            "#FFED6ANext Page",
            java.util.List.of("#bdc8c9Page " + (page + 2))
         );
         this.bindSlot(GuiLayout.PAGE_NEXT_SLOT, prefix + "next");
      }
   }
}
