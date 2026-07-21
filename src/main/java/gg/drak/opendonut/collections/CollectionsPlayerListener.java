package gg.drak.opendonut.collections;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.stats.VanillaCollectionsSync;
import gg.drak.opendonut.stats.VanillaStatsConfig;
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
      service.loadPlayer(player.getUniqueId());

      if (VanillaStatsConfig.useCollectionsVanillaStats()) {
         Bukkit.getScheduler().runTaskAsynchronously(DonutSMPCore.getInstance(), () -> {
            var totals = VanillaCollectionsSync.compute(player);
            Bukkit.getScheduler().runTask(DonutSMPCore.getInstance(), () -> {
               if (!player.isOnline()) {
                  return;
               }
               VanillaCollectionsSync.SyncResult result = VanillaCollectionsSync.apply(player, totals);
               if (!result.success()) {
                  DonutSMPCore.getInstance().getLogger().warning(
                     "[Collections] Vanilla sync failed for " + player.getName() + ": " + result.message()
                  );
               }
            });
         });
      }
   }

   @EventHandler
   public void onQuit(PlayerQuitEvent event) {
      CollectionsService service = CollectionsService.getInstance();
      if (service != null) {
         service.unloadPlayer(event.getPlayer().getUniqueId());
      }
   }
}
