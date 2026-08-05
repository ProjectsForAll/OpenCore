package gg.drak.opendonut.karma;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class KarmaListener implements Listener {
   private final KarmaService service;

   public KarmaListener(KarmaService service) {
      this.service = service;
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onJoin(PlayerJoinEvent event) {
      Player player = event.getPlayer();
      this.service.loadPlayer(player.getUniqueId());
      boolean firstJoin = !player.hasPlayedBefore();
      this.service.handleJoin(player, firstJoin);
   }

   @EventHandler(priority = EventPriority.MONITOR)
   public void onQuit(PlayerQuitEvent event) {
      this.service.unloadPlayer(event.getPlayer().getUniqueId());
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
   public void onChat(AsyncPlayerChatEvent event) {
      Player speaker = event.getPlayer();
      String message = event.getMessage();
      // Claim pending awards on the main thread so they race safely with auto wb/gg tasks.
      // KarmaService persists to DB asynchronously and never blocks the server thread.
      org.bukkit.Bukkit.getScheduler().runTask(
         gg.drak.opendonut.DonutSMPCore.getInstance(),
         () -> this.service.tryAwardFromChat(speaker, message)
      );
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onDeath(PlayerDeathEvent event) {
      Player victim = event.getEntity();
      this.service.handleDeath(victim);
   }
}
