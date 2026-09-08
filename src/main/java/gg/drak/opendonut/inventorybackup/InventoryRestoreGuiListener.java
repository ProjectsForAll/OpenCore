package gg.drak.opendonut.inventorybackup;

import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.InventoryHolder;
import gg.drak.opendonut.util.ChatText;

public final class InventoryRestoreGuiListener implements Listener {
   private final InventoryBackupService service;

   public InventoryRestoreGuiListener(InventoryBackupService service) {
      this.service = service;
   }

   @EventHandler
   public void onInventoryClick(InventoryClickEvent event) {
      InventoryHolder holder = event.getInventory().getHolder();
      if (!(holder instanceof InventoryRestoreGui gui)) {
         return;
      }

      event.setCancelled(true);
      if (!(event.getWhoClicked() instanceof Player admin)) {
         return;
      }

      int rawSlot = event.getRawSlot();
      if (rawSlot < 0 || rawSlot >= event.getView().getTopInventory().getSize()) {
         return;
      }

      Long snapshotId = gui.getSnapshotIdAtSlot(rawSlot);
      if (snapshotId == null) {
         return;
      }

      Player target = gui.getTarget();
      if (!target.isOnline()) {
         admin.sendMessage(LegacyColors.color("#FF5555That player is no longer online."));
         admin.closeInventory();
         return;
      }

      boolean includeExperience = event.getClick() == ClickType.SHIFT_LEFT || event.getClick() == ClickType.SHIFT_RIGHT;
      service.restoreSnapshot(target, snapshotId, includeExperience, admin);
   }
}
