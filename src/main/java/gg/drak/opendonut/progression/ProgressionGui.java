package gg.drak.opendonut.progression;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.stats.StatsContainer;
import gg.drak.opendonut.stats.StatsGuiRefresh;
import gg.drak.opendonut.stats.StatsRegistry;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class ProgressionGui extends AbstractInventoryGui {
   public static final String TITLE_RAW = "#FFD700&lProgression";
   public static final String TITLE = LegacyColors.color(TITLE_RAW);

   private static final int STARS_SLOT = 4;

   private final UUID targetUuid;
   private final String targetName;

   public ProgressionGui(Player viewer, UUID targetUuid, String targetName) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle(TITLE_RAW).build());
      this.targetUuid = targetUuid;
      this.targetName = targetName;
   }

   public void open() {
      StatsGuiRefresh.open(
         this.player,
         this.targetUuid,
         this.targetName,
         this,
         () -> {
            this.populate();
            this.player.openInventory(this.inventory);
         },
         this::populate
      );
   }

   public UUID getTargetUuid() {
      return this.targetUuid;
   }

   private void populate() {
      ItemStack[] contents = this.beginOrReuseShell(GuiLayout.SIZE_LARGE, TITLE_RAW);
      StatsRegistry registry = StatsRegistry.get();
      StatsContainer stats = registry == null ? null : registry.getOrCreate(this.targetUuid, this.targetName);
      boolean ready = stats != null && stats.isHydrated();

      ItemStack starsItem = new ItemStack(Material.NETHER_STAR);
      ItemMeta starsMeta = starsItem.getItemMeta();
      if (starsMeta != null) {
         starsMeta.setDisplayName(LegacyColors.color("#FFD700&l" + this.targetName + "'s Stars"));
         List<String> lore = new ArrayList<>();
         if (!ready) {
            lore.add(LegacyColors.color("#AAAAAALoading..."));
         } else {
            ProgressionService service = ProgressionService.getInstance();
            long stars = service.getStars(this.targetUuid);
            double currentXp = service.getCurrentLevelExperience(this.targetUuid);
            double neededXp = service.getNeededExperience(stars);
            double progress = service.getLevelProgress(this.targetUuid);
            double totalXp = service.getTotalExperience(this.targetUuid);
            lore.add(LegacyColors.color("#AAAAAACurrent stars: #00FC88" + stars));
            lore.add(LegacyColors.color("#AAAAAATotal weighted XP: #FFFFFF" + formatNumber(totalXp)));
            lore.add("");
            lore.add(LegacyColors.color("#AAAAAAProgress to next star"));
            lore.add(LegacyColors.color(buildProgressBar(progress)));
            lore.add(LegacyColors.color(
               "#AAAAAA" + formatNumber(currentXp) + " / " + formatNumber(neededXp) + " XP (#FFFFFF"
                  + (int) Math.round(progress * 100.0D)
                  + "%#AAAAAA)"
            ));
            lore.add("");
            lore.add(LegacyColors.color("#38C1FCCosmetic progression only"));
            lore.add(LegacyColors.color("#AAAAAANo combat or loot bonuses"));
         }
         starsMeta.setLore(lore);
         starsItem.setItemMeta(starsMeta);
      }
      contents[STARS_SLOT] = starsItem;

      int[] slots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      ProgressionStatType[] types = ProgressionStatType.values();
      int slotIndex = 0;
      ProgressionService service = ProgressionService.getInstance();

      for (ProgressionStatType type : types) {
         if (slotIndex >= slots.length) {
            break;
         }
         ItemStack item = new ItemStack(type.getIcon());
         ItemMeta meta = item.getItemMeta();
         if (meta != null) {
            meta.setDisplayName(LegacyColors.color("#00FC88&l" + type.getDisplayName()));
            if (!ready) {
               meta.setLore(List.of(LegacyColors.color("#AAAAAALoading...")));
            } else {
               double amount = service.getStat(this.targetUuid, type);
               double weight = type.getWeight();
               double weighted = amount * weight;
               meta.setLore(List.of(
                  LegacyColors.color("#AAAAAAAmount: #FFFFFF" + formatNumber(amount)),
                  LegacyColors.color("#AAAAAAWeight: #FFFFFF" + formatWeight(weight) + "x"),
                  LegacyColors.color("#AAAAAAWeighted XP: #38C1FC" + formatNumber(weighted)),
                  "",
                  LegacyColors.color("#AAAAAAContributes to stars")
               ));
            }
            item.setItemMeta(meta);
         }
         contents[slots[slotIndex++]] = item;
      }

      for (SkillType skill : SkillType.values()) {
         if (slotIndex >= slots.length) {
            break;
         }
         ItemStack item = new ItemStack(skill.getIcon());
         ItemMeta meta = item.getItemMeta();
         if (meta != null) {
            meta.setDisplayName(LegacyColors.color("#38C1FC&l" + skill.getDisplayName()));
            if (!ready || stats == null) {
               meta.setLore(List.of(LegacyColors.color("#AAAAAALoading...")));
            } else {
               int level = service.getSkillLevel(this.targetUuid, skill);
               double xp = stats.getSkillXp(skill);
               double xpPerLevel = gg.drak.opendonut.DonutSMPCore.getInstance().getConfig()
                  .getDouble("progression.skill-xp-per-level", 1000.0D);
               double skillProgress = xpPerLevel <= 0.0D ? 0.0D : (xp % xpPerLevel) / xpPerLevel;
               meta.setLore(List.of(
                  LegacyColors.color("#AAAAAASkill level: #00FC88" + level),
                  LegacyColors.color("#AAAAAAXP: #FFFFFF" + formatNumber(xp)),
                  LegacyColors.color(buildProgressBar(skillProgress))
               ));
            }
            item.setItemMeta(meta);
         }
         contents[slots[slotIndex++]] = item;
      }

      this.inventory.setContents(contents);
   }

   private static String buildProgressBar(double progress) {
      int filled = (int) Math.round(Math.max(0.0D, Math.min(1.0D, progress)) * 10.0D);
      StringBuilder bar = new StringBuilder("#38C1FC");
      for (int i = 0; i < 10; i++) {
         bar.append(i < filled ? "█" : "#AAAAAA█");
      }
      return bar.toString();
   }

   private static String formatNumber(double value) {
      if (Math.abs(value - Math.rint(value)) < 0.001D) {
         return String.valueOf((long) Math.rint(value));
      }
      return String.format("%.1f", value);
   }

   private static String formatWeight(double weight) {
      if (Math.abs(weight - Math.rint(weight)) < 0.001D) {
         return String.valueOf((long) Math.rint(weight));
      }
      return String.format("%.2f", weight);
   }
}
