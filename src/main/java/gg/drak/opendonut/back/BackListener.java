package gg.drak.opendonut.back;

import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

public final class BackListener implements Listener {
   private static final double MIN_DISTANCE_SQUARED = 0.01D;

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onDeath(PlayerDeathEvent event) {
      Player player = event.getEntity();
      BackLocationManager.getInstance().setDeathLocation(player.getUniqueId(), player.getLocation());
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onTeleport(PlayerTeleportEvent event) {
      UUID playerId = event.getPlayer().getUniqueId();
      if (BackLocationManager.getInstance().consumeIgnoreNextTeleport(playerId)) {
         return;
      }

      Location from = event.getFrom();
      Location to = event.getTo();
      if (to == null || from.getWorld() == null || to.getWorld() == null) {
         return;
      }
      if (from.getWorld().equals(to.getWorld()) && from.distanceSquared(to) < MIN_DISTANCE_SQUARED) {
         return;
      }

      BackLocationManager.getInstance().setPreviousLocation(event.getPlayer().getUniqueId(), from);
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onJoin(PlayerJoinEvent event) {
      UUID playerId = event.getPlayer().getUniqueId();
      BackLocationManager manager = BackLocationManager.getInstance();
      manager.markIgnoreNextTeleport(playerId);
      manager.hydrate(playerId);
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onQuit(PlayerQuitEvent event) {
      Player player = event.getPlayer();
      BackLocationManager manager = BackLocationManager.getInstance();
      manager.setLogoutLocation(player.getUniqueId(), player.getLocation());
      manager.rememberSession(player.getUniqueId());
   }
}
