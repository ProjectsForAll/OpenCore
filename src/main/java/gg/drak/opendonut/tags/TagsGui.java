package gg.drak.opendonut.tags;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.util.LegacyColors;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class TagsGui extends AbstractInventoryGui {
   public static final String TITLE_RAW = "#38C1FCChat Tags";
   public static final String TITLE = LegacyColors.color(TITLE_RAW);
   private static final int CLEAR_SLOT = GuiLayout.defaultBackSlot(GuiLayout.SIZE_LARGE);

   private final Map<Integer, String> slotTags = new HashMap<>();

   public TagsGui(Player player) {
      super(AbstractInventoryGui.GuiConfig.builder(player).cornerColorFromTitle(TITLE_RAW).build());
      this.populate();
   }

   public void open() {
      this.populate();
      this.player.openInventory(this.inventory);
   }

   private void populate() {
      this.slotTags.clear();
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, TITLE_RAW);

      TagManager manager = TagManager.getInstance();
      List<String> accessible = manager.getAccessibleTagIds(this.player);
      String activeId = manager.getActiveTagId(this.player.getUniqueId());

      int[] contentSlots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      for (int i = 0; i < accessible.size() && i < contentSlots.length; i++) {
         String tagId = accessible.get(i);
         int slot = contentSlots[i];

         String display = manager.getDisplay(tagId);
         boolean active = tagId.equals(activeId);
         ItemStack item = new ItemStack(active ? Material.LIME_DYE : Material.NAME_TAG);
         ItemMeta meta = item.getItemMeta();
         if (meta != null) {
            meta.setDisplayName(LegacyColors.color(display));
            meta.setLore(List.of(
               LegacyColors.color("#AAAAAAId: &f" + tagId),
               "",
               active
                  ? LegacyColors.color("#00FC88Currently active")
                  : LegacyColors.color("#38C1FCClick to activate")
            ));
            item.setItemMeta(meta);
         }

         contents[slot] = item;
         this.slotTags.put(slot, tagId);
      }

      if (accessible.isEmpty()) {
         ItemStack empty = new ItemStack(Material.BARRIER);
         ItemMeta meta = empty.getItemMeta();
         if (meta != null) {
            meta.setDisplayName(LegacyColors.color("#FF5555No tags available"));
            meta.setLore(List.of(
               LegacyColors.color("#AAAAAAAsk staff for a tag grant,"),
               LegacyColors.color("#AAAAAAor get permission nodes like"),
               LegacyColors.color("#AAAAAAdonuttags.tag.<tag-id>")
            ));
            empty.setItemMeta(meta);
         }
         contents[22] = empty;
      }

      ItemStack clear = new ItemStack(Material.GRAY_DYE);
      ItemMeta clearMeta = clear.getItemMeta();
      if (clearMeta != null) {
         clearMeta.setDisplayName(LegacyColors.color("#FF5555Clear Tag"));
         clearMeta.setLore(List.of(LegacyColors.color("#AAAAAAClick to remove your active tag")));
         clear.setItemMeta(clearMeta);
      }
      contents[CLEAR_SLOT] = clear;
      this.inventory.setContents(contents);
   }

   public String getTagAtSlot(int slot) {
      return this.slotTags.get(slot);
   }

   public int getClearSlot() {
      return CLEAR_SLOT;
   }
}
