package gg.drak.opendonut.staff.offline;

import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import skido.oOKoOoOK;

final class StaffOfflineJoinListener implements Listener {
   private final StaffOfflineService service;

   StaffOfflineJoinListener(StaffOfflineService service) {
      this.service = service;
   }

   @EventHandler(priority = EventPriority.HIGHEST)
   public void onSpawnLocation(AsyncPlayerSpawnLocationEvent event) {
      UUID uuid = event.getConnection().getProfile().getId();
      if (uuid == null) {
         return;
      }
      Optional<Location> pending = service.pendingTeleportLocation(uuid);
      pending.ifPresent(event::setSpawnLocation);
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent event) {
      Player player = event.getPlayer();
      oOKoOoOK.getInstance().runAtEntityLater(player, () -> service.applyOnJoin(player), 1L);
   }

   /**
    * Flight permissions are commonly per-world, so re-check on every world change.
    */
   @EventHandler
   public void onWorldChange(PlayerChangedWorldEvent event) {
      Player player = event.getPlayer();
      oOKoOoOK.getInstance().runAtEntityLater(player, () -> service.refreshFlightState(player), 1L);
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      service.saveFlyOnQuit(event.getPlayer());
   }
}
