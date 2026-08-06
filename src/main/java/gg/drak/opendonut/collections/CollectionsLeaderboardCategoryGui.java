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

public final class CollectionsLeaderboardCategoryGui extends AbstractInventoryGui {
   public static final String KEY_CATEGORY_TOTAL = "category-total";
   public static final int LIMIT = CollectionsLeaderboardHubGui.LIMIT;

   private final CollectionCategory category;
   private final Map<Integer, String> slotCollections = new HashMap<>();

   public CollectionsLeaderboardCategoryGui(Player viewer, CollectionCategory category) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle(titleRaw(category)).build());
      this.category = category;
      this.populate();
   }

   public void open() {
      this.populate();
      this.player.openInventory(this.inventory);
   }

   public CollectionCategory getCategory() {
      return this.category;
   }

   public String getCollectionAtSlot(int slot) {
      return this.slotCollections.get(slot);
   }

   public void openCategoryTotalBoard() {
      LeaderboardOpen.openAsync(
         this.player,
         this.category.accentColor() + "&l" + this.category.displayName() + " Total",
         "collected",
         LeaderboardCache.collectionsCategoryKey(this.category),
         () -> CollectionsService.getInstance().getCategoryLeaderboard(this.category, LIMIT),
         () -> new CollectionsLeaderboardCategoryGui(this.player, this.category).open()
      );
   }

   public void openCollectionBoard(String collectionId) {
      CollectionDefinition definition = CollectionsService.getInstance().getConfig().getDefinition(collectionId);
      if (definition == null) {
         return;
      }
      LeaderboardOpen.openAsync(
         this.player,
         definition.category().accentColor() + "&l" + definition.displayName() + " LB",
         "collected",
         LeaderboardCache.collectionsIdKey(collectionId),
         () -> CollectionsService.getInstance().getCollectionBoardEntries(collectionId, LIMIT),
         () -> new CollectionsLeaderboardCategoryGui(this.player, this.category).open()
      );
   }

   private void populate() {
      this.slotCollections.clear();
      String title = titleRaw(this.category);
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, title);

      contents[4] = GuiItems.button(
         Material.GOLD_INGOT,
         this.category.accentColor() + "&lAll " + this.category.displayName(),
         List.of(
            "#AAAAAACombined totals for this category.",
            "",
            "#bdc8c9Click: #bbff6aView leaderboard"
         )
      );
      this.bindSlot(4, KEY_CATEGORY_TOTAL);

      List<CollectionDefinition> definitions = CollectionsService.getInstance().getConfig().getDefinitions(this.category);
      int[] slots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      int index = 0;
      for (int slot : slots) {
         if (index >= definitions.size()) {
            break;
         }
         CollectionDefinition definition = definitions.get(index++);
         contents[slot] = GuiItems.button(
            definition.icon(),
            this.category.accentColor() + "&l" + definition.displayName(),
            List.of(
               "#AAAAAASpecific collection leaderboard.",
               "",
               "#bdc8c9Click: #bbff6aView"
            )
         );
         this.bindSlot(slot, "col:" + definition.id());
         this.slotCollections.put(slot, definition.id());
      }

      int backSlot = this.resolveBackSlot(GuiLayout.SIZE_LARGE);
      contents[backSlot] = GuiItems.returnButton();
      this.bindSlot(backSlot, "back");

      this.inventory.setContents(contents);
   }

   private static String titleRaw(CollectionCategory category) {
      return category.accentColor() + "&l" + category.displayName() + " Leaderboards";
   }
}
