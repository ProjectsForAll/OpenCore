package gg.drak.opendonut.staff.offline;

import io.papermc.paper.event.player.AsyncPlayerSpawnLocationEvent;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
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
}
