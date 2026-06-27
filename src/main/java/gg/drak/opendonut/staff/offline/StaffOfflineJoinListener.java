package gg.drak.opendonut.staff.offline;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import skido.oOKoOoOK;

final class StaffOfflineJoinListener implements Listener {
   private final StaffOfflineService service;

   StaffOfflineJoinListener(StaffOfflineService service) {
      this.service = service;
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent event) {
      oOKoOoOK.getInstance().runLater(() -> service.applyOnJoin(event.getPlayer()), 1L);
   }
}
