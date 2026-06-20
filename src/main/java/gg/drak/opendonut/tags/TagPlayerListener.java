package gg.drak.opendonut.tags;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class TagPlayerListener implements Listener {
   @EventHandler
   public void onJoin(PlayerJoinEvent event) {
      TagManager manager = TagManager.getInstance();
      if (manager != null) {
         manager.loadPlayer(event.getPlayer().getUniqueId());
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      TagManager manager = TagManager.getInstance();
      if (manager != null) {
         manager.unloadPlayer(event.getPlayer().getUniqueId());
      }
   }
}
