package gg.drak.opendonut.withertoggle;

import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;

public final class WitherToggleListener implements Listener {
   public static final String DISABLED_MESSAGE =
      "Spawning withers is currently disabled. Ask an admin to enable it for you.";

   private final WitherToggleService service;

   public WitherToggleListener(WitherToggleService service) {
      this.service = service;
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onBlockPlace(BlockPlaceEvent event) {
      if (!this.service.isEnabled()) {
         return;
      }
      if (!WitherStructure.isWitherRelated(event.getBlockPlaced().getType())) {
         return;
      }
      if (!WitherStructure.isCompleteNear(event.getBlockPlaced())) {
         return;
      }

      event.setCancelled(true);
      event.getPlayer().sendMessage(LegacyColors.color("#FF5555" + DISABLED_MESSAGE));
   }

   @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
   public void onCreatureSpawn(CreatureSpawnEvent event) {
      if (!this.service.isEnabled()) {
         return;
      }
      if (event.getEntityType() != EntityType.WITHER) {
         return;
      }
      if (event.getSpawnReason() != CreatureSpawnEvent.SpawnReason.BUILD_WITHER) {
         return;
      }

      event.setCancelled(true);
      Player nearest = null;
      double best = Double.MAX_VALUE;
      for (Player player : event.getLocation().getWorld().getPlayers()) {
         double dist = player.getLocation().distanceSquared(event.getLocation());
         if (dist < best && dist <= 64.0D) {
            best = dist;
            nearest = player;
         }
      }
      if (nearest != null) {
         nearest.sendMessage(LegacyColors.color("#FF5555" + DISABLED_MESSAGE));
      }
   }
}
