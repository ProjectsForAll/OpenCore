package gg.drak.opendonut.enderchest;

import gg.drak.opendonut.staff.offline.EnderChestSyncService;
import gg.drak.opendonut.util.LegacyColors;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import skido.oOKoOoOK;

/**
 * Database-backed view of an offline player ender chest. Edits are saved back as
 * a pending offline edit and applied when the owner next joins, matching how
 * offline inventory edits behave.
 */
public final class OfflineEnderChestGui implements InventoryHolder {
   private final UUID targetUuid;
   private final String targetName;
   private final boolean canEdit;
   private final Inventory inventory;

   private OfflineEnderChestGui(UUID targetUuid, String targetName, boolean canEdit, ItemStack[] contents) {
      this.targetUuid = targetUuid;
      this.targetName = targetName;
      this.canEdit = canEdit;
      this.inventory = Bukkit.createInventory(
         this,
         EnderChestSyncService.MAX_SIZE,
         LegacyColors.color("#38C1FC" + targetName + "#AAAAAA (offline ender chest)")
      );
      this.inventory.setContents(contents);
   }

   /**
    * Loads the stored ender chest off the server thread and opens it. Returns
    * immediately; the view appears once the load completes.
    */
   public static void open(Player viewer, UUID targetUuid, String targetName, boolean canEdit) {
      EnderChestSyncService service = EnderChestSyncService.getInstance();
      if (service == null) {
         viewer.sendMessage(LegacyColors.color("#FF5555Ender chest storage is unavailable."));
         return;
      }
      oOKoOoOK.getInstance().runAsync(() -> {
         ItemStack[] contents = service.loadForOffline(targetUuid);
         oOKoOoOK.getInstance().runAtEntity(viewer, () -> {
            if (!viewer.isOnline()) {
               return;
            }
            viewer.openInventory(new OfflineEnderChestGui(targetUuid, targetName, canEdit, contents).getInventory());
            viewer.sendMessage(LegacyColors.color(
               "#AAAAAAOpened offline ender chest for #38C1FC" + targetName + "#AAAAAA."
            ));
         });
      });
   }

   @Override
   public Inventory getInventory() {
      return inventory;
   }

   public static final class GuiListener implements Listener {
      public static void register(JavaPlugin plugin) {
         plugin.getServer().getPluginManager().registerEvents(new GuiListener(), plugin);
      }

      /**
       * A viewer without edit permission must not be able to pull items out: the
       * close handler would not save, so anything removed would exist both in
       * their inventory and still in the stored row.
       */
      @EventHandler(ignoreCancelled = true)
      public void onClick(InventoryClickEvent event) {
         OfflineEnderChestGui gui = guiOf(event.getInventory());
         if (gui == null || gui.canEdit) {
            return;
         }
         // Shift-clicking from the player inventory also moves items into the view.
         event.setCancelled(true);
      }

      @EventHandler(ignoreCancelled = true)
      public void onDrag(InventoryDragEvent event) {
         OfflineEnderChestGui gui = guiOf(event.getInventory());
         if (gui == null || gui.canEdit) {
            return;
         }
         event.setCancelled(true);
      }

      private static OfflineEnderChestGui guiOf(Inventory inventory) {
         return inventory != null && inventory.getHolder() instanceof OfflineEnderChestGui gui ? gui : null;
      }

      @EventHandler
      public void onClose(InventoryCloseEvent event) {
         if (!(event.getInventory().getHolder() instanceof OfflineEnderChestGui gui)) {
            return;
         }
         if (!gui.canEdit) {
            return;
         }
         EnderChestSyncService service = EnderChestSyncService.getInstance();
         if (service == null) {
            return;
         }

         Player online = Bukkit.getPlayer(gui.targetUuid);
         if (online != null && online.isOnline()) {
            // They came back while the view was open, so write straight through.
            ItemStack[] contents = event.getInventory().getContents();
            Inventory enderChest = online.getEnderChest();
            ItemStack[] vanilla = new ItemStack[enderChest.getSize()];
            System.arraycopy(contents, 0, vanilla, 0, Math.min(vanilla.length, contents.length));
            enderChest.setContents(vanilla);
            online.updateInventory();
            return;
         }

         service.saveOfflineEdit(gui.targetUuid, gui.targetName, event.getInventory().getContents());
         if (event.getPlayer() instanceof Player viewer) {
            viewer.sendMessage(LegacyColors.color(
               "#AAAAAAChanges to #38C1FC" + gui.targetName
                  + "#AAAAAA's ender chest will apply when they join."
            ));
         }
      }
   }
}
