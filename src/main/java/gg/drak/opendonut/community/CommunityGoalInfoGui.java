package gg.drak.opendonut.community;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class CommunityGoalInfoGui extends AbstractInventoryGui {
   public static final String KEY_PREV = "community-info-prev";
   public static final String KEY_NEXT = "community-info-next";
   public static final String KEY_BACK = "community-info-back";

   private final CommunityGoal goal;
   private final List<Map.Entry<String, Long>> rules;
   private final int page;
   private final int[] contentSlots;

   public CommunityGoalInfoGui(Player viewer, CommunityGoal goal, int page) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle("#00FC88Community Goal Info").build());
      this.goal = goal;
      this.rules = new ArrayList<>(goal.pointRulesSnapshot().entrySet());
      this.rules.sort(
         Comparator.<Map.Entry<String, Long>>comparingLong(Map.Entry::getValue)
            .reversed()
            .thenComparing(Map.Entry::getKey)
      );
      this.contentSlots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      int maxPage = Math.max(0, (this.rules.size() - 1) / Math.max(1, this.contentSlots.length));
      this.page = Math.max(0, Math.min(page, maxPage));
   }

   public void open() {
      String title = "#00FC88&lGoal Info: " + this.goal.id() + " #AAAAAA#" + (this.page + 1);
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, title);
      contents[4] = summaryItem(this.goal);

      int pageSize = this.contentSlots.length;
      int start = this.page * pageSize;
      int end = Math.min(this.rules.size(), start + pageSize);
      for (int index = start; index < end; index++) {
         Map.Entry<String, Long> rule = this.rules.get(index);
         int slot = this.contentSlots[index - start];
         contents[slot] = ruleItem(this.goal.type(), rule.getKey(), rule.getValue());
         this.bindSlot(slot, "rule:" + rule.getKey());
      }

      if (this.rules.isEmpty()) {
         contents[22] = GuiItems.button(
            Material.BARRIER,
            "#FF5555No targets configured",
            List.of("#AAAAAAThis goal has no point rules yet.")
         );
      }

      int backSlot = this.resolveBackSlot(GuiLayout.SIZE_LARGE);
      contents[backSlot] = GuiItems.returnButton();
      this.bindSlot(backSlot, KEY_BACK);
      if (this.page > 0) {
         int previousSlot = GuiLayout.pagePrevSlot(backSlot);
         contents[previousSlot] = GuiItems.pagePreviousButton(this.page);
         this.bindSlot(previousSlot, KEY_PREV);
      }
      if (end < this.rules.size()) {
         int nextSlot = GuiLayout.pageNextSlot(backSlot);
         contents[nextSlot] = GuiItems.pageNextButton(this.page + 2);
         this.bindSlot(nextSlot, KEY_NEXT);
      }
      this.finishAndOpen(contents);
   }

   public void openPage(int newPage) {
      new CommunityGoalInfoGui(this.player, this.goal, newPage).open();
   }

   public int getPage() {
      return this.page;
   }

   private static ItemStack summaryItem(CommunityGoal goal) {
      ArrayList<String> lore = new ArrayList<>();
      lore.add("#AAAAAAtype: #FFFFFF" + goal.type().name());
      lore.add("#AAAAAAstatus: #FFFFFF" + goal.status().name());
      lore.add("#AAAAAAstarted: #FFFFFF" + startedText(goal.startedAt()));
      if (goal.timedEndAt() > 0L) {
         lore.add("#AAAAAAend time: #FFFFFF" + CommunityGoalsService.formatDateTime(goal.timedEndAt()));
      } else {
         lore.add("#AAAAAAend time: #FFFFFFNo time limit");
      }
      if (goal.endedAt() > 0L) {
         lore.add("#AAAAAAended: #FFFFFF" + CommunityGoalsService.formatDateTime(goal.endedAt()));
      }
      lore.add("");
      lore.add("#AAAAAAConfigured targets: #00FC88" + goal.pointRulesSnapshot().size());
      return GuiItems.button(Material.NETHER_STAR, "#00FC88&l" + goal.id(), lore);
   }

   private static ItemStack ruleItem(CommunityGoalType type, String targetKey, long points) {
      RuleDisplay display = decodeRule(type, targetKey);
      String prettyTarget = prettyTarget(display.activity(), display.targetKey());
      String targetLabel = display.activity() == CommunityGoalType.MINING ? "Block" : "Entity";
      return GuiItems.button(
         iconFor(display.activity(), display.targetKey()),
         "#FFFFFF" + prettyTarget,
         List.of(
            "#AAAAAA" + targetLabel + ": #FFFFFF" + prettyTarget,
            "#AAAAAAPoints: #00FC88" + points,
            "",
            "#AAAAAAEarned when this target is " + (display.activity() == CommunityGoalType.MINING ? "broken." : "killed.")
         )
      );
   }

   private static RuleDisplay decodeRule(CommunityGoalType goalType, String storedKey) {
      if (goalType != CommunityGoalType.BOTH) {
         return new RuleDisplay(goalType, storedKey);
      }
      int separator = storedKey.indexOf(':');
      if (separator > 0 && separator < storedKey.length() - 1) {
         CommunityGoalType activity = CommunityGoalType.parseSetupCategory(storedKey.substring(0, separator));
         if (activity != null) {
            return new RuleDisplay(activity, storedKey.substring(separator + 1));
         }
      }
      if (storedKey.equals(CommunityGoalType.MINING.targetKey())) {
         return new RuleDisplay(CommunityGoalType.MINING, storedKey);
      }
      return new RuleDisplay(CommunityGoalType.KILLING, storedKey);
   }

   private static Material iconFor(CommunityGoalType type, String targetKey) {
      if (type == CommunityGoalType.MINING) {
         Material material = Material.matchMaterial(targetKey);
         return material == null || !material.isItem() ? Material.STONE : material;
      }
      if (targetKey.equals(type.targetKey())) {
         return Material.ZOMBIE_SPAWN_EGG;
      }
      Material spawnEgg = Material.matchMaterial(targetKey + "_spawn_egg");
      if (spawnEgg != null) {
         return spawnEgg;
      }
      if (targetKey.equalsIgnoreCase(EntityType.PLAYER.name())) {
         return Material.PLAYER_HEAD;
      }
      return Material.NAME_TAG;
   }

   private static String prettyTarget(CommunityGoalType type, String targetKey) {
      if (targetKey.equals(type.targetKey())) {
         return "All " + type.targetLabel();
      }
      String[] parts = targetKey.split("_");
      StringBuilder result = new StringBuilder();
      for (String part : parts) {
         if (part.isEmpty()) {
            continue;
         }
         if (!result.isEmpty()) {
            result.append(' ');
         }
         result.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1).toLowerCase(Locale.ROOT));
      }
      return result.toString();
   }

   private static String startedText(long startedAt) {
      return startedAt <= 0L ? "Not started" : CommunityGoalsService.formatDateTime(startedAt);
   }

   private record RuleDisplay(CommunityGoalType activity, String targetKey) {
   }
}
