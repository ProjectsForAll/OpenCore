package gg.drak.opendonut.inventorybackup;

import gg.drak.opendonut.duels.DuelSafety;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public final class InventoryBackupListener implements Listener {
   private final InventoryBackupService service;

   public InventoryBackupListener(InventoryBackupService service) {
      this.service = service;
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onJoin(PlayerJoinEvent event) {
      InventoryBackupConfig config = service.config();
      if (!config.isEnabled() || !config.saveOnJoin()) {
         return;
      }

      Player player = event.getPlayer();
      if (!config.isWorldTracked(player.getWorld().getName())) {
         return;
      }

      service.saveDelayed(player, SaveTrigger.JOIN, 40L);
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onQuit(PlayerQuitEvent event) {
      InventoryBackupConfig config = service.config();
      if (!config.isEnabled() || !config.saveOnLeave()) {
         return;
      }
      service.save(event.getPlayer(), SaveTrigger.LEAVE, true);
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onContainerOpen(InventoryOpenEvent event) {
      InventoryBackupConfig config = service.config();
      if (!config.isEnabled() || !config.saveOnContainerOpen()) {
         return;
      }
      if (!(event.getPlayer() instanceof Player player)) {
         return;
      }
      if (!isExternalContainer(event.getInventory().getType())) {
         return;
      }
      service.save(player, SaveTrigger.CONTAINER_OPEN);
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onContainerClose(InventoryCloseEvent event) {
      InventoryBackupConfig config = service.config();
      if (!config.isEnabled() || !config.saveOnContainerClose()) {
         return;
      }
      if (!(event.getPlayer() instanceof Player player)) {
         return;
      }
      if (!isExternalContainer(event.getInventory().getType())) {
         return;
      }
      service.save(player, SaveTrigger.CONTAINER_CLOSE);
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onTeleport(PlayerTeleportEvent event) {
      InventoryBackupConfig config = service.config();
      if (!config.isEnabled() || !config.saveOnTeleport()) {
         return;
      }

      if (event.getFrom().getWorld() == null) {
         return;
      }
      if (event.getTo() != null && event.getTo().getWorld() != null
         && event.getFrom().getWorld().equals(event.getTo().getWorld())
         && event.getFrom().distanceSquared(event.getTo()) < 0.01D) {
         return;
      }

      if (config.isWorldTracked(event.getFrom().getWorld().getName())) {
         service.save(event.getPlayer(), SaveTrigger.TELEPORT);
      }
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onDeath(PlayerDeathEvent event) {
      InventoryBackupConfig config = service.config();
      if (!config.isEnabled() || !config.saveOnDeath()) {
         return;
      }
      // Duel fights use temporary item copies — never snapshot those as "real" deaths.
      if (DuelSafety.shouldBlockGraves(event.getEntity())) {
         return;
      }
      service.save(event.getEntity(), SaveTrigger.DEATH);
   }

   private static boolean isExternalContainer(InventoryType type) {
      return switch (type) {
         case CHEST, BARREL, SHULKER_BOX, ENDER_CHEST, HOPPER, DROPPER, DISPENSER,
              FURNACE, BLAST_FURNACE, SMOKER, BREWING, ANVIL, BEACON, ENCHANTING,
              GRINDSTONE, LECTERN, LOOM, STONECUTTER, CARTOGRAPHY, WORKBENCH -> true;
         default -> false;
      };
   }
}
