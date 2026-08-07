package gg.drak.opendonut.homes;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import skido.KKo0KKoOK;

/**
 * Paginated list of every home the player has set.
 */
public final class HomesAllGui extends AbstractInventoryGui {
   public static final String TITLE_RAW = "#37A2FFAll Homes";
   public static final String KEY_BACK = "back";
   public static final String KEY_PREV = "prev";
   public static final String KEY_NEXT = "next";
   public static final String KEY_TELEPORT = "tp:";
   public static final String KEY_DELETE = "del:";

   private final List<KKo0KKoOK> homes;
   private final int page;
   private final int[] contentSlots;
   private final Map<Integer, KKo0KKoOK> homeBySlot = new HashMap<>();

   public HomesAllGui(Player viewer, List<KKo0KKoOK> homes, int page) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle(TITLE_RAW).build());
      this.homes = HomesSupport.sortedHomes(homes);
      this.contentSlots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      int maxPage = Math.max(0, (this.homes.size() - 1) / Math.max(1, this.contentSlots.length));
      this.page = Math.max(0, Math.min(page, maxPage));
      this.populate();
   }

   public static void open(Player player, List<KKo0KKoOK> homes, int page) {
      new HomesAllGui(player, homes, page).finishOpen();
   }

   public void finishOpen() {
      this.player.openInventory(this.inventory);
   }

   public int page() {
      return this.page;
   }

   public List<KKo0KKoOK> homes() {
      return this.homes;
   }

   private void populate() {
      String title = TITLE_RAW + " #AAAAAA#" + (this.page + 1);
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, title);

      int pageSize = this.contentSlots.length;
      int start = this.page * pageSize;
      int end = Math.min(this.homes.size(), start + pageSize);

      for (int i = start; i < end; i++) {
         KKo0KKoOK home = this.homes.get(i);
         int slot = this.contentSlots[i - start];
         this.homeBySlot.put(slot, home);
         contents[slot] = GuiItems.button(
            Material.LIGHT_BLUE_BED,
            "#37A2FFHome #" + home.getNumber() + HomesSupport.nameSuffix(home),
            List.of(
               "#AAAAAAWorld: #FFFFFF" + (home.getWorldName() == null ? "unknown" : home.getWorldName()),
               "",
               "#00FC88Click #FFFFFF→ teleport",
               "#FF5555Shift-click #FFFFFF→ delete"
            )
         );
         this.bindSlot(slot, KEY_TELEPORT + home.getNumber());
      }

      if (this.homes.isEmpty()) {
         contents[22] = GuiItems.button(
            Material.BARRIER,
            "#FF5555No homes",
            List.of("#AAAAAAUse /sethome to create one.")
         );
      }

      int backSlot = this.resolveBackSlot(GuiLayout.SIZE_LARGE);
      contents[backSlot] = GuiItems.returnButton();
      this.bindSlot(backSlot, KEY_BACK);

      if (this.page > 0) {
         int prev = GuiLayout.pagePrevSlot(backSlot);
         contents[prev] = GuiItems.pagePreviousButton(this.page);
         this.bindSlot(prev, KEY_PREV);
      }
      if (end < this.homes.size()) {
         int next = GuiLayout.pageNextSlot(backSlot);
         contents[next] = GuiItems.pageNextButton(this.page + 2);
         this.bindSlot(next, KEY_NEXT);
      }

      this.inventory.setContents(contents);
   }
}
