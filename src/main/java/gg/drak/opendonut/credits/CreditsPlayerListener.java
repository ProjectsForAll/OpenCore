package gg.drak.opendonut.credits;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class CreditsPlayerListener implements Listener {
   @EventHandler
   public void onJoin(PlayerJoinEvent event) {
      CreditsManager manager = CreditsManager.getInstance();
      if (manager != null) {
         manager.loadPlayer(event.getPlayer().getUniqueId());
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      CreditsManager manager = CreditsManager.getInstance();
      if (manager != null) {
         manager.unloadPlayer(event.getPlayer().getUniqueId());
      }
   }
}
