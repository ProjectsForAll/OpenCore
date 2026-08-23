package gg.drak.opendonut.collections;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiItems;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.stats.StatsContainer;
import gg.drak.opendonut.stats.StatsGuiRefresh;
import gg.drak.opendonut.stats.StatsRegistry;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class CollectionsCategoryGui extends AbstractInventoryGui {
   private final CollectionCategory category;
   private final UUID targetUuid;
   private final String targetName;
   private final Map<Integer, String> slotCollections = new HashMap<>();

   public CollectionsCategoryGui(Player viewer, CollectionCategory category, UUID targetUuid, String targetName) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle(category.accentColor() + category.displayName()).build());
      this.category = category;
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

   public CollectionCategory getCategory() {
      return this.category;
   }

   public UUID getTargetUuid() {
      return this.targetUuid;
   }

   public String getTargetName() {
      return this.targetName;
   }

   public String getCollectionAtSlot(int slot) {
      return this.slotCollections.get(slot);
   }

   public int getBackSlot() {
      return GuiLayout.defaultBackSlot(GuiLayout.SIZE_LARGE);
   }

   private void populate() {
      this.slotCollections.clear();
      String title = this.category.accentColor() + "&l" + this.category.displayName() + " Collections";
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
      List<CollectionDefinition> definitions = service.getConfig().getDefinitions(this.category);
      int[] contentSlots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);

      for (int i = 0; i < definitions.size() && i < contentSlots.length; i++) {
         CollectionDefinition definition = definitions.get(i);
         int slot = contentSlots[i];
         long amount = ready ? service.getAmount(this.targetUuid, definition) : 0L;
         int tier = definition.getTier(amount);
         int totalTiers = definition.tiers().length;
         long next = definition.getNextThreshold(amount);
         boolean maxed = definition.isMaxed(amount);

         ItemStack item = new ItemStack(definition.icon());
         ItemMeta meta = item.getItemMeta();
         if (meta != null) {
            String tierLabel = tier > 0 ? " " + CollectionsFormat.toRoman(tier) : "";
            meta.setDisplayName(LegacyColors.color("#FFFFFF" + definition.displayName() + tierLabel));
            List<String> lore = new ArrayList<>();
            if (!ready) {
               lore.add(LegacyColors.color("#AAAAAALoading..."));
            } else {
               lore.add(LegacyColors.color("#AAAAAACollected: #FFFFFF" + CollectionsFormat.formatAmount(amount)));
               lore.add(LegacyColors.color(
                  "#AAAAAATier: #FFFFFF" + tier + "/" + totalTiers
                     + " #AAAAAA(" + CollectionsFormat.formatPercent(tier, totalTiers) + "%)"
               ));
               if (maxed) {
                  lore.add(LegacyColors.color("#00FC88MAXED OUT"));
               } else {
                  lore.add(LegacyColors.color("#AAAAAANext tier at: #FFFFFF" + CollectionsFormat.formatAmount(next)));
               }
               if (this.targetUuid.equals(this.player.getUniqueId()) && service.getConfig().tierRewardsEnabled()) {
                  int waiting = service.countUnclaimedForCollection(this.targetUuid, definition);
                  if (waiting > 0) {
                     lore.add(LegacyColors.color(
                        "#00FC88" + waiting + " reward" + (waiting == 1 ? "" : "s") + " ready to claim!"
                     ));
                  }
               }
            }
            lore.add("");
            lore.add(LegacyColors.color("#38C1FCClick to view details!"));
            meta.setLore(lore);
            item.setItemMeta(meta);
         }

         contents[slot] = item;
         this.slotCollections.put(slot, definition.id());
         this.bindSlot(slot, "collection:" + definition.id());
      }

      contents[this.getBackSlot()] = GuiItems.returnButton();
      this.bindSlot(this.getBackSlot(), "__back__");
      this.inventory.setContents(contents);
   }
}
