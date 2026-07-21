package gg.drak.opendonut.playtime;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.util.LegacyColors;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import skido.oOoOKKoOK;

public final class PlaytimeGui extends AbstractInventoryGui {
   public static final String TITLE_RAW = "#FFE600&lPlaytime";
   public static final String KEY_TOP = "top";
   public static final String KEY_BACK = "back";

   private static final int HEAD_SLOT = 13;
   private static final int CLOCK_SLOT = 21;
   private static final int BREAKDOWN_SLOT = 23;
   private static final int TOP_SLOT = 31;

   private final UUID targetUuid;
   private final String targetName;

   public PlaytimeGui(Player viewer, UUID targetUuid, String targetName) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle(TITLE_RAW).build());
      this.targetUuid = targetUuid;
      this.targetName = targetName == null || targetName.isBlank() ? "Unknown" : targetName;
   }

   public void open() {
      OfflinePlayer target = Bukkit.getOfflinePlayer(this.targetUuid);
      long ticks = PlaytimeLeaderboards.ticks(target);
      String shortFormat = PlaytimeFormat.format(ticks);
      String detailed = PlaytimeFormat.formatDetailed(ticks);

      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, TITLE_RAW);

      contents[HEAD_SLOT] = oOoOKKoOK.getInstance().createSkull(
         this.targetUuid,
         LegacyColors.color("#FFE600&l" + this.targetName),
         List.of(
            LegacyColors.color("#AAAAAATotal playtime: #00FC88" + shortFormat),
            LegacyColors.color("#AAAAAADetailed: #FFFFFF" + detailed),
            "",
            LegacyColors.color("#bdc8c9Vanilla Minecraft playtime")
         )
      );

      contents[CLOCK_SLOT] = GuiItems.button(
         Material.CLOCK,
         "#FFE600&lTotal Playtime",
         List.of(
            "#FFFFFF" + shortFormat,
            "",
            "#AAAAAA" + detailed
         )
      );

      contents[BREAKDOWN_SLOT] = GuiItems.button(
         Material.PAPER,
         "#38C1FC&lBreakdown",
         List.of(
            "#AAAAAADays: #FFFFFF" + PlaytimeFormat.days(ticks),
            "#AAAAAAHours: #FFFFFF" + PlaytimeFormat.hoursPart(ticks),
            "#AAAAAAMinutes: #FFFFFF" + PlaytimeFormat.minutesPart(ticks),
            "#AAAAAASeconds: #FFFFFF" + PlaytimeFormat.secondsPart(ticks)
         )
      );

      contents[TOP_SLOT] = GuiItems.button(
         Material.GOLDEN_HELMET,
         "#FFD700&lPlaytime Leaderboard",
         List.of(
            "#AAAAAASee who has the most playtime.",
            "",
            "#bdc8c9Click: #bbff6aOpen /playtimetop"
         )
      );
      this.bindSlot(TOP_SLOT, KEY_TOP);

      int backSlot = this.resolveBackSlot(GuiLayout.SIZE_LARGE);
      contents[backSlot] = GuiItems.returnButton();
      this.bindSlot(backSlot, KEY_BACK);

      this.finishAndOpen(contents);
      oOoOKKoOK.getInstance().applySkulls(this.player, this.inventory, Map.of(HEAD_SLOT, this.targetUuid));
   }

   public UUID getTargetUuid() {
      return this.targetUuid;
   }

   public String getTargetName() {
      return this.targetName;
   }
}
