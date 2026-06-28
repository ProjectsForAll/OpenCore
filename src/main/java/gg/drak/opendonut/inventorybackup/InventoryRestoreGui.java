package gg.drak.opendonut.inventorybackup;

import gg.drak.opendonut.gui.AbstractInventoryGui;
import gg.drak.opendonut.gui.GuiLayout;
import gg.drak.opendonut.util.LegacyColors;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class InventoryRestoreGui extends AbstractInventoryGui {
   private static final DateTimeFormatter FORMATTER =
      DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

   private final Player target;
   private final Map<Integer, Long> restoreSlots = new HashMap<>();

   public InventoryRestoreGui(Player viewer, Player target, List<SnapshotSummary> summaries) {
      super(GuiConfig.builder(viewer).cornerColorFromTitle("#38C1FCInv Backups").build());
      this.target = target;
      this.populate(summaries);
   }

   public void open() {
      this.player.openInventory(this.inventory);
   }

   public Player getTarget() {
      return this.target;
   }

   public Long getSnapshotIdAtSlot(int slot) {
      return this.restoreSlots.get(slot);
   }

   private void populate(List<SnapshotSummary> summaries) {
      this.restoreSlots.clear();
      String title = "#38C1FCInv Backups: #FFFFFF" + this.target.getName();
      ItemStack[] contents = this.beginShell(GuiLayout.SIZE_LARGE, title);

      if (summaries.isEmpty()) {
         ItemStack empty = new ItemStack(Material.BARRIER);
         ItemMeta meta = empty.getItemMeta();
         if (meta != null) {
            meta.setDisplayName(LegacyColors.color("#FF5555No saved inventories"));
            meta.setLore(List.of(
               LegacyColors.color("#AAAAAAThis player has no snapshots yet.")
            ));
            empty.setItemMeta(meta);
         }
         contents[22] = empty;
         this.inventory.setContents(contents);
         return;
      }

      int[] contentSlots = GuiLayout.listContentSlots(GuiLayout.SIZE_LARGE);
      for (int i = 0; i < summaries.size() && i < contentSlots.length; i++) {
         SnapshotSummary summary = summaries.get(i);
         int slot = contentSlots[i];

         ItemStack restore = new ItemStack(Material.EMERALD);
         ItemMeta meta = restore.getItemMeta();
         if (meta != null) {
            meta.setDisplayName(LegacyColors.color("#00FC88Restore Snapshot #" + summary.id()));
            meta.setLore(List.of(
               LegacyColors.color("#AAAAAAWorld: #FFFFFF" + summary.world()),
               LegacyColors.color("#AAAAAATrigger: #FFFFFF" + summary.trigger().label()),
               LegacyColors.color("#AAAAAATime: #FFFFFF" + FORMATTER.format(Instant.ofEpochMilli(summary.createdAt()))),
               LegacyColors.color("#AAAAAAItems: #FFFFFF" + summary.itemCount()),
               LegacyColors.color("#AAAAAAXP: #FFFFFF" + summary.totalExperience() + " (#FFFFFFLvl " + summary.level() + "#AAAAAA)"),
               "",
               LegacyColors.color("#00FC88Click #FFFFFF→ restore items only"),
               LegacyColors.color("#00FC88Shift-click #FFFFFF→ restore items + XP")
            ));
            restore.setItemMeta(meta);
         }

         contents[slot] = restore;
         this.restoreSlots.put(slot, summary.id());
      }

      this.inventory.setContents(contents);
   }
}
