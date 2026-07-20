package gg.drak.opendonut.progression;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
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
         () -> ProgressionService.getInstance().getStarsLeaderboard(LIMIT),
         () -> new ProgressionLeaderboardHubGui(this.player).open()
      );
   }

   public void openTotalExpBoard() {
      LeaderboardOpen.openAsync(
         this.player,
         "#38C1FC&lTotal Exp Leaderboard",
         "exp",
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
         () -> ProgressionService.getInstance().getStatLeaderboard(type, LIMIT),
         () -> new ProgressionLeaderboardHubGui(this.player).open()
      );
   }

   private void populate() {
      this.slotTypes.clear();
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, TITLE_RAW);

      contents[11] = GuiItems.button(
         Material.NETHER_STAR,
         "#FFD700&lStars",
         List.of(
            "#AAAAAAOverall progression star ranks.",
            "",
            "#bdc8c9Click: #bbff6aView"
         )
      );
      this.bindSlot(11, KEY_STARS);

      contents[15] = GuiItems.button(
         Material.EXPERIENCE_BOTTLE,
         "#38C1FC&lTotal Experience",
         List.of(
            "#AAAAAAWeighted total from all exp gains.",
            "",
            "#bdc8c9Click: #bbff6aView"
         )
      );
      this.bindSlot(15, KEY_TOTAL_EXP);

      int[] slots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      // Skip first row-ish slots used by stars/total; start listing types lower.
      int index = 0;
      ProgressionStatType[] types = ProgressionStatType.values();
      for (int slot : slots) {
         if (slot < 19) {
            continue;
         }
         if (index >= types.length) {
            break;
         }
         ProgressionStatType type = types[index++];
         contents[slot] = GuiItems.button(
            type.getIcon(),
            "#00FC88&l" + type.getDisplayName(),
            List.of(
               "#AAAAAAWeight: #FFFFFF" + type.getWeight() + "x",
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
}
