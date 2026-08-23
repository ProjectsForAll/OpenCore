package gg.drak.opendonut.collections;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.stats.StatsContainer;
import gg.drak.opendonut.stats.StatsGuiRefresh;
import gg.drak.opendonut.stats.StatsRegistry;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class CollectionDetailGui extends AbstractInventoryGui {
   /** First inner content slot on the tier row (row 3); later tiers wrap via {@link GuiLayout#listContentSlots}. */
   private static final int TIER_START_SLOT = 28;
   private static final int MAX_DISPLAYED_TIERS = 10;
   private static final int[] TIER_SLOTS = resolveTierSlots();
   private static final int LEADERBOARD_SLOT = 15;
   private static final int ICON_SLOT = 13;

   private static int[] resolveTierSlots() {
      int[] contentSlots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      int start = 0;
      while (start < contentSlots.length && contentSlots[start] < TIER_START_SLOT) {
         start++;
      }
      int count = Math.min(MAX_DISPLAYED_TIERS, contentSlots.length - start);
      if (count <= 0) {
         return new int[0];
      }
      int[] slots = new int[count];
      System.arraycopy(contentSlots, start, slots, 0, count);
      return slots;
   }

   private final CollectionDefinition definition;
   private final UUID targetUuid;
   private final String targetName;

   public CollectionDetailGui(Player viewer, CollectionDefinition definition, UUID targetUuid, String targetName) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle(definition.displayName()).build());
      this.definition = definition;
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

   public CollectionDefinition getDefinition() {
      return this.definition;
   }

   public UUID getTargetUuid() {
      return this.targetUuid;
   }

   public String getTargetName() {
      return this.targetName;
   }

   public int getTierSlot(int tierIndex) {
      if (tierIndex < 1 || tierIndex > TIER_SLOTS.length) {
         return -1;
      }
      return TIER_SLOTS[tierIndex - 1];
   }

   public int getTierAtSlot(int slot) {
      for (int i = 0; i < TIER_SLOTS.length; i++) {
         if (TIER_SLOTS[i] == slot) {
            return i + 1;
         }
      }
      return -1;
   }

   public int getBackSlot() {
      return GuiLayout.defaultBackSlot(GuiLayout.SIZE_LARGE);
   }

   private void populate() {
      String title = "#FFFFFF&l" + this.definition.displayName();
      ItemStack[] contents = this.beginOrReuseShell(GuiLayout.SIZE_LARGE, title);
      ItemStack filler = GuiItems.filler(Material.GRAY_STAINED_GLASS_PANE);

      for (int slot = 0; slot < contents.length; slot++) {
         if (contents[slot] == null) {
            contents[slot] = filler.clone();
         }
      }

      CollectionsService service = CollectionsService.getInstance();
      StatsRegistry registry = StatsRegistry.get();
      StatsContainer stats = registry == null ? null : registry.getOrCreate(this.targetUuid, this.targetName);
      boolean ready = stats != null && stats.isHydrated();
      long amount = ready ? service.getAmount(this.targetUuid, this.definition) : 0L;
      int currentTier = this.definition.getTier(amount);
      int nextTierIndex = currentTier >= this.definition.tiers().length ? -1 : currentTier + 1;
      boolean viewingSelf = this.targetUuid.equals(this.player.getUniqueId());
      boolean rewardsEnabled = service.getConfig().tierRewardsEnabled();

      ItemStack icon = new ItemStack(this.definition.icon());
      ItemMeta iconMeta = icon.getItemMeta();
      if (iconMeta != null) {
         iconMeta.setDisplayName(LegacyColors.color("#FFED6A&l" + this.definition.displayName()));
         List<String> iconLore = new ArrayList<>();
         if (!viewingSelf) {
            iconLore.add(LegacyColors.color("#AAAAAAPlayer: #FFFFFF" + this.targetName));
            iconLore.add("");
         }
         if (!ready) {
            iconLore.add(LegacyColors.color("#AAAAAALoading..."));
         } else {
            iconLore.add(LegacyColors.color("#AAAAAACollected: #FFFFFF" + CollectionsFormat.formatAmount(amount)));
         }
         iconLore.add(LegacyColors.color(
            "#AAAAAATier: #FFFFFF" + currentTier + "/" + this.definition.tiers().length
               + " #AAAAAA(" + CollectionsFormat.formatPercent(currentTier, this.definition.tiers().length) + "%)"
         ));
         if (viewingSelf && rewardsEnabled) {
            int waiting = service.countUnclaimedForCollection(this.targetUuid, this.definition);
            if (waiting > 0) {
               iconLore.add(LegacyColors.color(
                  "#00FC88" + waiting + " reward" + (waiting == 1 ? "" : "s") + " ready to claim"
               ));
            }
         }
         if (this.definition.isMaxed(amount)) {
            iconLore.add(LegacyColors.color("#00FC88MAXED OUT"));
         } else {
            iconLore.add(LegacyColors.color("#AAAAAANext tier: #FFFFFF" + CollectionsFormat.formatAmount(this.definition.getNextThreshold(amount))));
         }
         iconMeta.setLore(iconLore);
         icon.setItemMeta(iconMeta);
      }
      contents[ICON_SLOT] = icon;

      for (int tierIndex = 1; tierIndex <= this.definition.tiers().length && tierIndex <= TIER_SLOTS.length; tierIndex++) {
         long threshold = this.definition.getTierThreshold(tierIndex);
         boolean completed = amount >= threshold;
         boolean claimed = completed && service.isClaimed(this.targetUuid, this.definition.id(), tierIndex);
         boolean claimable = completed && !claimed && viewingSelf && rewardsEnabled;

         Material paneMaterial;
         String status;
         String clickHint;
         if (claimable) {
            paneMaterial = Material.LIME_STAINED_GLASS_PANE;
            long karma = service.getConfig().karmaForLevel(tierIndex);
            status = "#00FC88Ready to claim (+" + karma + " karma)";
            clickHint = "#bbff6aClick to claim reward";
         } else if (completed) {
            paneMaterial = Material.GREEN_STAINED_GLASS_PANE;
            status = claimed ? "#AAAAAAClaimed" : "#00FC88Completed";
            clickHint = viewingSelf && rewardsEnabled
               ? "#bdc8c9Already claimed"
               : "#bdc8c9Click for tier info";
         } else if (tierIndex == nextTierIndex) {
            paneMaterial = Material.YELLOW_STAINED_GLASS_PANE;
            status = "#FFED6ACurrent Goal";
            clickHint = "#bdc8c9Click for tier info";
         } else {
            paneMaterial = Material.RED_STAINED_GLASS_PANE;
            status = "#FF5555Locked";
            clickHint = "#bdc8c9Click for tier info";
         }

         int slot = TIER_SLOTS[tierIndex - 1];
         ItemStack tierItem = new ItemStack(paneMaterial);
         ItemMeta tierMeta = tierItem.getItemMeta();
         if (tierMeta != null) {
            tierMeta.setDisplayName(LegacyColors.color(
               (claimable ? "#00FC88&l" : "#FFFFFF") + "Level " + tierIndex
                  + " #AAAAAA(" + CollectionsFormat.toRoman(tierIndex) + ")"
            ));
            List<String> lore = new ArrayList<>();
            lore.add(LegacyColors.color("#AAAAAARequirement: #FFFFFF" + CollectionsFormat.formatAmount(threshold)));
            lore.add(LegacyColors.color(status));
            if (rewardsEnabled && (claimable || completed)) {
               lore.add(LegacyColors.color(
                  "#AAAAAAReward: #FFFFFF" + service.getConfig().karmaForLevel(tierIndex) + " karma"
               ));
            }
            lore.add("");
            lore.add(LegacyColors.color(clickHint));
            tierMeta.setLore(lore);
            if (claimable) {
               tierMeta.addEnchant(Enchantment.UNBREAKING, 1, true);
               tierMeta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
            tierItem.setItemMeta(tierMeta);
         }
         contents[slot] = tierItem;
         this.bindSlot(slot, "tier:" + tierIndex);
      }

      ItemStack leaderboardItem = new ItemStack(Material.GOLDEN_HELMET);
      ItemMeta leaderboardMeta = leaderboardItem.getItemMeta();
      if (leaderboardMeta != null) {
         leaderboardMeta.setDisplayName(LegacyColors.color("#FFD700&lTop Collectors"));
         List<String> lore = new ArrayList<>();
         lore.add(LegacyColors.color("#AAAAAATop 10 for " + this.definition.displayName()));
         lore.add("");
         List<CollectionsService.LeaderboardEntry> top = service.getLeaderboard(this.definition.id(), 10);
         if (top.isEmpty()) {
            lore.add(LegacyColors.color("#AAAAAANo entries yet."));
         } else {
            for (CollectionsService.LeaderboardEntry entry : top) {
               lore.add(LegacyColors.color(
                  "#FFD700#" + entry.rank() + " #FFFFFF" + entry.playerName()
                     + " #AAAAAA- #FFFFFF" + CollectionsFormat.formatAmount(entry.amount())
               ));
            }
         }
         leaderboardMeta.setLore(lore);
         leaderboardItem.setItemMeta(leaderboardMeta);
      }
      contents[LEADERBOARD_SLOT] = leaderboardItem;

      contents[this.getBackSlot()] = GuiItems.returnButton();
      this.bindSlot(this.getBackSlot(), "__back__");
      this.inventory.setContents(contents);
   }
}
