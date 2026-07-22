package gg.drak.opendonut.collections;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class CollectionsPlayerListener implements Listener {
   @EventHandler
   public void onJoin(PlayerJoinEvent event) {
      CollectionsService service = CollectionsService.getInstance();
      if (service == null) {
         return;
      }
      // Vanilla mode is read-through via PlayerStatsMiddleware — never copy into the DB.
      service.loadPlayer(event.getPlayer().getUniqueId());
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      CollectionsService service = CollectionsService.getInstance();
      if (service != null) {
         service.unloadPlayer(event.getPlayer().getUniqueId());
      }
   }
}
