package gg.drak.opendonut.tags;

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

public final class TagsGui implements InventoryHolder {
   public static final String TITLE = LegacyColors.color("#38C1FCChat Tags");
   private static final int CLEAR_SLOT = 49;

   private final Player player;
   private final Inventory inventory;
   private final Map<Integer, String> slotTags = new HashMap<>();

   public TagsGui(Player player) {
      this.player = player;
      this.inventory = Bukkit.createInventory(this, 54, TITLE);
      this.populate();
   }

   public void open() {
      this.player.openInventory(this.inventory);
   }

   private void populate() {
      this.inventory.clear();
      this.slotTags.clear();

      TagManager manager = TagManager.getInstance();
      List<String> accessible = manager.getAccessibleTagIds(this.player);
      String activeId = manager.getActiveTagId(this.player.getUniqueId());

      int slot = 0;
      for (String tagId : accessible) {
         if (slot >= 45) {
            break;
         }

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

         this.inventory.setItem(slot, item);
         this.slotTags.put(slot, tagId);
         slot++;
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
         this.inventory.setItem(22, empty);
      }

      ItemStack clear = new ItemStack(Material.GRAY_DYE);
      ItemMeta clearMeta = clear.getItemMeta();
      if (clearMeta != null) {
         clearMeta.setDisplayName(LegacyColors.color("#FF5555Clear Tag"));
         clearMeta.setLore(List.of(LegacyColors.color("#AAAAAAClick to remove your active tag")));
         clear.setItemMeta(clearMeta);
      }
      this.inventory.setItem(CLEAR_SLOT, clear);
   }

   public String getTagAtSlot(int slot) {
      return this.slotTags.get(slot);
   }

   public int getClearSlot() {
      return CLEAR_SLOT;
   }

   @Override
   public Inventory getInventory() {
      return this.inventory;
   }
}
