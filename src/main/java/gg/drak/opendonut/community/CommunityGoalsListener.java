package gg.drak.opendonut.community;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDeathEvent;

public final class CommunityGoalsListener implements Listener {
   private final CommunityGoalsService service;

   public CommunityGoalsListener(CommunityGoalsService service) {
      this.service = service;
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onBlockBreak(BlockBreakEvent event) {
      this.service.recordBlock(event.getPlayer(), event.getBlock().getType().name());
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onBlockPlace(BlockPlaceEvent event) {
      this.service.recordBlockPlace(event.getPlayer(), event.getBlockPlaced().getType().name());
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onEntityDeath(EntityDeathEvent event) {
      Player killer = event.getEntity().getKiller();
      if (killer != null) {
         this.service.recordKill(killer, event.getEntity().getType().name());
      }
   }
}
