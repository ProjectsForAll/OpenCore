package gg.drak.opendonut.leaderboards.gui;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class LeaderboardsHubGui extends AbstractInventoryGui {
   public static final String TITLE_RAW = "#FFED6A&lLeaderboards";

   private static final int[] BOARD_SLOTS = {10, 12, 14, 16, 20, 24};
   private static final ServerLeaderboardType[] BOARD_ORDER = {
      ServerLeaderboardType.MONEY,
      ServerLeaderboardType.DEATHS,
      ServerLeaderboardType.PLAYTIME,
      ServerLeaderboardType.MOB_KILLS,
      ServerLeaderboardType.BLOCKS_BROKEN,
      ServerLeaderboardType.BLOCKS_PLACED
   };

   private final Map<Integer, ServerLeaderboardType> slotTypes = new HashMap<>();

   public LeaderboardsHubGui(Player viewer) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle(TITLE_RAW).build());
      this.populate();
   }

   public void open() {
      this.populate();
      this.player.openInventory(this.inventory);
   }

   public ServerLeaderboardType getTypeAtSlot(int slot) {
      return this.slotTypes.get(slot);
   }

   public void openBoard(ServerLeaderboardType type) {
      ServerLeaderboards.open(this.player, type, () -> new LeaderboardsHubGui(this.player).open());
   }

   private void populate() {
      this.slotTypes.clear();
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_MEDIUM, TITLE_RAW);

      for (int i = 0; i < BOARD_ORDER.length && i < BOARD_SLOTS.length; i++) {
         ServerLeaderboardType type = BOARD_ORDER[i];
         int slot = BOARD_SLOTS[i];
         contents[slot] = GuiItems.button(
            type.icon(),
            type.titleRaw(),
            List.of(
               "#AAAAAAView the " + type.displayName().toLowerCase() + " leaderboard.",
               "",
               "#bdc8c9Click: #bbff6aOpen"
            )
         );
         this.bindSlot(slot, "board:" + type.name());
         this.slotTypes.put(slot, type);
      }

      int backSlot = this.resolveBackSlot(GuiLayout.SIZE_MEDIUM);
      contents[backSlot] = GuiItems.returnButton();
      this.bindSlot(backSlot, "back");

      this.inventory.setContents(contents);
   }
}
