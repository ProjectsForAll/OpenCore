package gg.drak.opendonut.pacifism;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

/**
 * Remembers who placed explosive / hazard blocks and entities for a short window.
 */
public final class PacifismPlacerTracker {
   private static final Map<String, UUID> BLOCK_PLACERS = new ConcurrentHashMap<>();
   private static final Map<UUID, UUID> ENTITY_PLACERS = new ConcurrentHashMap<>();
   private static final Map<String, BukkitTask> BLOCK_EXPIRY = new ConcurrentHashMap<>();

   private PacifismPlacerTracker() {
   }

   public static void trackBlock(Block block, Player placer, long ticks) {
      if (block == null || placer == null) {
         return;
      }
      String key = key(block.getLocation());
      BLOCK_PLACERS.put(key, placer.getUniqueId());
      BukkitTask previous = BLOCK_EXPIRY.remove(key);
      if (previous != null) {
         previous.cancel();
      }
      org.bukkit.plugin.Plugin plugin = gg.drak.opendonut.DonutSMPCore.getInstance();
      if (plugin == null) {
         return;
      }
      BukkitTask task = org.bukkit.Bukkit.getScheduler().runTaskLater(plugin, () -> {
         BLOCK_PLACERS.remove(key);
         BLOCK_EXPIRY.remove(key);
      }, Math.max(1L, ticks));
      BLOCK_EXPIRY.put(key, task);
   }

   public static void trackEntity(Entity entity, Player placer) {
      if (entity == null || placer == null) {
         return;
      }
      ENTITY_PLACERS.put(entity.getUniqueId(), placer.getUniqueId());
   }

   public static void clearEntity(Entity entity) {
      if (entity != null) {
         ENTITY_PLACERS.remove(entity.getUniqueId());
      }
   }

   public static UUID getPlacer(Location location) {
      if (location == null) {
         return null;
      }
      return BLOCK_PLACERS.get(key(location));
   }

   public static UUID getPlacer(Entity entity) {
      if (entity == null) {
         return null;
      }
      return ENTITY_PLACERS.get(entity.getUniqueId());
   }

   private static String key(Location location) {
      return location.getWorld().getName()
         + ";" + location.getBlockX()
         + "," + location.getBlockY()
         + "," + location.getBlockZ();
   }
}
