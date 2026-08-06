package gg.drak.opendonut.progression;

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

public final class ProgressionLeaderboardHubGui extends AbstractInventoryGui {
   public static final String TITLE_RAW = "#FFD700&lProgression Leaderboards";
   public static final String KEY_STARS = "stars";
   public static final String KEY_TOTAL_EXP = "total-exp";
   public static final int LIMIT = 100;

   private static final int STARS_SLOT = 3;
   private static final int TOTAL_EXP_SLOT = 5;

   private final Map<Integer, ProgressionStatType> slotTypes = new HashMap<>();

   public ProgressionLeaderboardHubGui(Player viewer) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle(TITLE_RAW).build());
      this.populate();
   }

   public void open() {
      this.populate();
      this.player.openInventory(this.inventory);
   }

   public ProgressionStatType getTypeAtSlot(int slot) {
      return this.slotTypes.get(slot);
   }

   public void openStarsBoard() {
      LeaderboardOpen.openAsync(
         this.player,
         "#FFD700&lStars Leaderboard",
         "stars",
         LeaderboardCache.PROGRESSION_STARS,
         () -> ProgressionService.getInstance().getStarsLeaderboard(LIMIT),
         () -> new ProgressionLeaderboardHubGui(this.player).open()
      );
   }

   public void openTotalExpBoard() {
      LeaderboardOpen.openAsync(
         this.player,
         "#38C1FC&lTotal Exp Leaderboard",
         "exp",
         LeaderboardCache.PROGRESSION_WEIGHTED,
         () -> ProgressionService.getInstance().getWeightedExperienceLeaderboard(LIMIT),
         () -> new ProgressionLeaderboardHubGui(this.player).open()
      );
   }

   public void openStatBoard(ProgressionStatType type) {
      if (type == null) {
         return;
      }
      LeaderboardOpen.openAsync(
         this.player,
         "#00FC88&l" + type.getDisplayName() + " LB",
         type.getDisplayName().toLowerCase(),
         LeaderboardCache.progressionStatKey(type),
         () -> ProgressionService.getInstance().getStatLeaderboard(type, LIMIT),
         () -> new ProgressionLeaderboardHubGui(this.player).open()
      );
   }

   private void populate() {
      this.slotTypes.clear();
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, TITLE_RAW);

      contents[STARS_SLOT] = GuiItems.button(
         Material.NETHER_STAR,
         "#FFD700&lStars",
         List.of(
            "#AAAAAAOverall progression star ranks.",
            "",
            "#bdc8c9Click: #bbff6aView"
         )
      );
      this.bindSlot(STARS_SLOT, KEY_STARS);

      contents[TOTAL_EXP_SLOT] = GuiItems.button(
         Material.EXPERIENCE_BOTTLE,
         "#38C1FC&lTotal Experience",
         List.of(
            "#AAAAAAWeighted total from all exp gains.",
            "",
            "#bdc8c9Click: #bbff6aView"
         )
      );
      this.bindSlot(TOTAL_EXP_SLOT, KEY_TOTAL_EXP);

      int[] slots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      int index = 0;
      for (ProgressionStatType type : ProgressionStatType.values()) {
         if (index >= slots.length) {
            break;
         }
         int slot = slots[index++];
         contents[slot] = GuiItems.button(
            type.getIcon(),
            "#00FC88&l" + type.getDisplayName(),
            List.of(
               "#AAAAAATop players by " + type.getDisplayName().toLowerCase() + ".",
               "#AAAAAAWeight: #FFFFFF" + formatWeight(type.getWeight()) + "x",
               "",
               "#bdc8c9Click: #bbff6aView leaderboard"
            )
         );
         this.bindSlot(slot, "stat:" + type.name());
         this.slotTypes.put(slot, type);
      }

      int backSlot = this.resolveBackSlot(GuiLayout.SIZE_LARGE);
      contents[backSlot] = GuiItems.returnButton();
      this.bindSlot(backSlot, "back");

      this.inventory.setContents(contents);
   }

   private static String formatWeight(double weight) {
      if (Math.abs(weight - Math.rint(weight)) < 0.001D) {
         return String.valueOf((long) Math.rint(weight));
      }
      return String.format("%.2f", weight);
   }
}
