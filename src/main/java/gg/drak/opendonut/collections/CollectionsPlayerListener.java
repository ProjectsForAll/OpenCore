package gg.drak.opendonut.collections;

import gg.drak.opendonut.DonutSMPCore;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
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
      Player player = event.getPlayer();
      // Vanilla mode is read-through via PlayerStatsMiddleware — never copy into the DB.
      service.loadPlayer(player.getUniqueId());

      if (!service.getConfig().tierRewardsEnabled() || !service.getConfig().remindOnJoin()) {
         return;
      }

      DonutSMPCore plugin = DonutSMPCore.getInstance();
      if (plugin == null) {
         return;
      }
      // Delay so login spam / resource packs settle first.
      Bukkit.getScheduler().runTaskLater(plugin, () -> {
         if (player.isOnline()) {
            CollectionsNotifier.notifyUnclaimedRewards(player);
         }
      }, 40L);
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      CollectionsService service = CollectionsService.getInstance();
      if (service != null) {
         service.unloadPlayer(event.getPlayer().getUniqueId());
      }
   }
}
