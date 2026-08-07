package gg.drak.opendonut.leaderboards.gui;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import skido.oOoOKKoOK;

/**
 * Paginated leaderboard GUI that places placeholder heads immediately, then fills textures
 * asynchronously via {@link oOoOKKoOK#applySkulls}.
 */
public final class AsyncHeadLeaderboardGui extends AbstractInventoryGui {
   public static final String KEY_PREV = "lb-prev";
   public static final String KEY_NEXT = "lb-next";
   public static final String KEY_BACK = "lb-back";

   private final String titleRaw;
   private final String scoreNoun;
   private final List<LeaderboardEntry> entries;
   private final int page;
   private final Runnable backAction;
   private final int[] contentSlots;

   public AsyncHeadLeaderboardGui(
      Player viewer,
      String titleRaw,
      String scoreNoun,
      List<LeaderboardEntry> entries,
      int page,
      Runnable backAction
   ) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle(titleRaw).build());
      this.titleRaw = titleRaw;
      this.scoreNoun = scoreNoun == null ? "score" : scoreNoun;
      this.entries = entries == null ? List.of() : entries;
      this.contentSlots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      int maxPage = Math.max(0, (this.entries.size() - 1) / Math.max(1, this.contentSlots.length));
      this.page = Math.max(0, Math.min(page, maxPage));
      this.backAction = backAction;
   }

   public void open() {
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, this.titleRaw + " #AAAAAA#" + (this.page + 1));
      Map<Integer, UUID> slotToUuid = new HashMap<>();

      int pageSize = this.contentSlots.length;
      int start = this.page * pageSize;
      int end = Math.min(this.entries.size(), start + pageSize);

      for (int i = start; i < end; i++) {
         LeaderboardEntry entry = this.entries.get(i);
         int slot = this.contentSlots[i - start];
         String nameColor = rankColor(entry.rank());
         String display = LegacyColors.color(
            nameColor + "#" + entry.rank() + " #FFFFFF" + entry.playerName()
         );
         List<String> lore = List.of(
            LegacyColors.color("#AAAAAA" + capitalize(this.scoreNoun) + ": #00FC88" + entry.scoreLabel()),
            "",
            LegacyColors.color("#bdc8c9Player head loads in the background.")
         );
         contents[slot] = oOoOKKoOK.getInstance().createSkull(entry.uuid(), display, lore);
         slotToUuid.put(slot, entry.uuid());
         this.bindSlot(slot, "entry:" + entry.uuid());
      }

      if (this.entries.isEmpty()) {
         contents[22] = GuiItems.button(
            Material.BARRIER,
            "#FF5555No entries yet",
            List.of("#AAAAAANobody has progress here yet.")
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
      if (end < this.entries.size()) {
         int next = GuiLayout.pageNextSlot(backSlot);
         contents[next] = GuiItems.pageNextButton(this.page + 2);
         this.bindSlot(next, KEY_NEXT);
      }

      this.finishAndOpen(contents);
      oOoOKKoOK.getInstance().applySkulls(this.player, this.inventory, slotToUuid);
   }

   public void openPage(int newPage) {
      new AsyncHeadLeaderboardGui(
         this.player, this.titleRaw, this.scoreNoun, this.entries, newPage, this.backAction
      ).open();
   }

   public int getPage() {
      return this.page;
   }

   public String getTitleRaw() {
      return this.titleRaw;
   }

   public Runnable getBackAction() {
      return this.backAction;
   }

   private static String rankColor(int rank) {
      return switch (rank) {
         case 1 -> "#FFD700";
         case 2 -> "#C0C0C0";
         case 3 -> "#CD7F32";
         default -> "#38C1FC";
      };
   }

   private static String capitalize(String value) {
      if (value == null || value.isEmpty()) {
         return "";
      }
      return Character.toUpperCase(value.charAt(0)) + value.substring(1);
   }
}
