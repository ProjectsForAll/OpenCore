package gg.drak.opendonut.afk;

import gg.drak.opendonut.DonutSMPCore;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Only genuine player activity clears AFK / resets the idle timer.
 * Interact, fishing, inventory clicks, and look-only movement are ignored so
 * auto-fishers and auto-clickers stay AFK.
 */
public final class AfkListener implements Listener {
   private final AfkService service;

   public AfkListener(AfkService service) {
      this.service = service;
   }

   @EventHandler
   public void onJoin(PlayerJoinEvent event) {
      this.service.loadPlayer(event.getPlayer());
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      this.service.unloadPlayer(event.getPlayer());
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onMove(PlayerMoveEvent event) {
      Location from = event.getFrom();
      Location to = event.getTo();
      if (to == null) {
         return;
      }
      if (from.getBlockX() == to.getBlockX()
         && from.getBlockY() == to.getBlockY()
         && from.getBlockZ() == to.getBlockZ()) {
         return;
      }
      this.service.recordActivity(event.getPlayer());
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onChat(AsyncPlayerChatEvent event) {
      Player player = event.getPlayer();
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      if (plugin == null) {
         return;
      }
      plugin.getServer().getScheduler().runTask(plugin, () -> {
         if (player.isOnline()) {
            this.service.recordActivity(player);
         }
      });
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onCommand(PlayerCommandPreprocessEvent event) {
      String message = event.getMessage();
      if (message == null) {
         return;
      }
      String body = message.startsWith("/") ? message.substring(1) : message;
      String label = body.split("\\s+", 2)[0].toLowerCase();
      int colon = label.lastIndexOf(':');
      if (colon >= 0) {
         label = label.substring(colon + 1);
      }
      if (label.equals("afk")) {
         return;
      }
      this.service.recordActivity(event.getPlayer());
   }
}
