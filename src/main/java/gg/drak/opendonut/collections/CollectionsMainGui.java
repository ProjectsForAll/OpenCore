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
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class CollectionsMainGui extends AbstractInventoryGui {
   public static final String TITLE_RAW = "#FFED6A&lCollections";
   public static final String TITLE = LegacyColors.color(TITLE_RAW);

   private static final int[] CATEGORY_SLOTS = {20, 21, 22, 23, 24};
   private static final CollectionCategory[] CATEGORY_ORDER = {
      CollectionCategory.FARMING,
      CollectionCategory.MINING,
      CollectionCategory.COMBAT,
      CollectionCategory.FORAGING,
      CollectionCategory.FISHING
   };

   private final UUID targetUuid;
   private final String targetName;

   public CollectionsMainGui(Player viewer, UUID targetUuid, String targetName) {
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

   public String getTargetName() {
      return this.targetName;
   }

   public CollectionCategory getCategoryAtSlot(int slot) {
      for (int i = 0; i < CATEGORY_SLOTS.length; i++) {
         if (CATEGORY_SLOTS[i] == slot) {
            return CATEGORY_ORDER[i];
         }
      }
      return null;
   }

   private void populate() {
      ItemStack[] contents = this.beginOrReuseShell(GuiLayout.SIZE_LARGE, TITLE_RAW);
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
      CollectionsService.Progress overall = ready ? service.getProgress(this.targetUuid) : null;

      ItemStack summary = new ItemStack(Material.BOOK);
      ItemMeta summaryMeta = summary.getItemMeta();
      if (summaryMeta != null) {
         summaryMeta.setDisplayName(LegacyColors.color("#FFED6A&lCollection Progress"));
         List<String> lore = new ArrayList<>();
         if (!this.targetUuid.equals(this.player.getUniqueId())) {
            lore.add(LegacyColors.color("#AAAAAAViewing: #FFFFFF" + this.targetName));
            lore.add("");
         }
         if (!ready || overall == null) {
            lore.add(LegacyColors.color("#AAAAAALoading..."));
         } else {
            lore.add(LegacyColors.color("#AAAAAATier Progress: #00FC88" + overall.tierPercent() + "%"));
            lore.add(LegacyColors.color(
               "#AAAAAATiers: #00FC88" + overall.completedTiers()
                  + "#AAAAAA/#FFFFFF" + overall.totalTiers()
            ));
            lore.add(LegacyColors.color(
               "#AAAAAAMaxed: #00FC88" + overall.maxedCollections()
                  + "#AAAAAA/#FFFFFF" + overall.totalCollections()
            ));
            if (this.targetUuid.equals(this.player.getUniqueId()) && service.getConfig().tierRewardsEnabled()) {
               int waiting = service.countUnclaimedRewards(this.targetUuid);
               if (waiting > 0) {
                  lore.add(LegacyColors.color(
                     "#00FC88" + waiting + " reward" + (waiting == 1 ? "" : "s") + " waiting to claim!"
                  ));
               }
            }
         }
         lore.add("");
         lore.add(LegacyColors.color("#AAAAAAClick a category below to view collections."));
         summaryMeta.setLore(lore);
         summary.setItemMeta(summaryMeta);
      }
      contents[4] = summary;

      for (int i = 0; i < CATEGORY_ORDER.length; i++) {
         CollectionCategory category = CATEGORY_ORDER[i];
         int slot = CATEGORY_SLOTS[i];
         ItemStack item = new ItemStack(category.icon());
         ItemMeta meta = item.getItemMeta();
         if (meta != null) {
            meta.setDisplayName(LegacyColors.color(category.accentColor() + "&l" + category.displayName()));
            if (!ready) {
               meta.setLore(List.of(LegacyColors.color("#AAAAAALoading...")));
            } else {
               CollectionsService.Progress categoryProgress = service.getProgress(category, this.targetUuid);
               meta.setLore(List.of(
                  LegacyColors.color(
                     "#AAAAAAProgress: #FFFFFF" + categoryProgress.completedTiers()
                        + "/" + categoryProgress.totalTiers()
                        + " #AAAAAA(" + categoryProgress.tierPercent() + "%)"
                  ),
                  LegacyColors.color(
                     "#AAAAAAMaxed: #FFFFFF" + categoryProgress.maxedCollections()
                        + "/" + categoryProgress.totalCollections()
                  ),
                  "",
                  LegacyColors.color("#38C1FCClick to view " + category.displayName() + " collections!")
               ));
            }
            item.setItemMeta(meta);
         }

         contents[slot] = item;
         this.bindSlot(slot, "category:" + category.name());
      }

      this.inventory.setContents(contents);
   }
}
