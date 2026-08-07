package gg.drak.opendonut.collections;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.leaderboards.gui.LeaderboardCache;
import gg.drak.opendonut.leaderboards.gui.LeaderboardOpen;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class CollectionsLeaderboardHubGui extends AbstractInventoryGui {
   public static final String TITLE_RAW = "#FFED6A&lCollections Leaderboards";
   public static final String KEY_OVERALL = "overall";
   public static final int LIMIT = LeaderboardCache.LIMIT;

   private static final int[] CATEGORY_SLOTS = {20, 21, 22, 23, 24};
   private static final CollectionCategory[] CATEGORY_ORDER = {
      CollectionCategory.FARMING,
      CollectionCategory.MINING,
      CollectionCategory.COMBAT,
      CollectionCategory.FORAGING,
      CollectionCategory.FISHING
   };

   private final Map<Integer, CollectionCategory> slotCategories = new HashMap<>();

   public CollectionsLeaderboardHubGui(Player viewer) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle(TITLE_RAW).build());
      this.populate();
   }

   public void open() {
      this.populate();
      this.player.openInventory(this.inventory);
   }

   public CollectionCategory getCategoryAtSlot(int slot) {
      return this.slotCategories.get(slot);
   }

   public void openOverallBoard() {
      LeaderboardOpen.openAsync(
         this.player,
         "#FFED6A&lOverall Collections",
         "collected",
         LeaderboardCache.COLLECTIONS_OVERALL,
         () -> CollectionsService.getInstance().getOverallLeaderboard(LIMIT),
         () -> new CollectionsLeaderboardHubGui(this.player).open()
      );
   }

   public void openCategoryBoard(CollectionCategory category) {
      if (category == null) {
         return;
      }
      new CollectionsLeaderboardCategoryGui(this.player, category).open();
   }

   private void populate() {
      this.slotCategories.clear();
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, TITLE_RAW);

      contents[13] = GuiItems.button(
         Material.NETHER_STAR,
         "#FFED6A&lOverall",
         List.of(
            "#AAAAAATotal items collected across every collection.",
            "",
            "#bdc8c9Click: #bbff6aView leaderboard"
         )
      );
      this.bindSlot(13, KEY_OVERALL);

      for (int i = 0; i < CATEGORY_SLOTS.length; i++) {
         CollectionCategory category = CATEGORY_ORDER[i];
         int slot = CATEGORY_SLOTS[i];
         contents[slot] = GuiItems.button(
            category.icon(),
            category.accentColor() + "&l" + category.displayName(),
            List.of(
               "#AAAAAABrowse this category's leaderboards.",
               "",
               "#bdc8c9Click: #bbff6aOpen"
            )
         );
         this.bindSlot(slot, "cat:" + category.name());
         this.slotCategories.put(slot, category);
      }

      int backSlot = this.resolveBackSlot(GuiLayout.SIZE_LARGE);
      contents[backSlot] = GuiItems.returnButton();
      this.bindSlot(backSlot, "back");

      this.inventory.setContents(contents);
   }
}
