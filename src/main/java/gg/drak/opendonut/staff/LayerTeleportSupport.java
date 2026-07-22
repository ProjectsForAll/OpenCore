package gg.drak.opendonut.staff;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

/**
 * Vertical teleport helpers for /top, /down, and /upper.
 *
 * <p>A "layer" is a standable floor separated from the previous floor by at least 2 air blocks
 * at the same X/Z column.
 */
public final class LayerTeleportSupport {
   private LayerTeleportSupport() {
   }

   public static Optional<Location> top(Player player) {
      World world = player.getWorld();
      int x = player.getLocation().getBlockX();
      int z = player.getLocation().getBlockZ();
      int min = world.getMinHeight();
      int max = world.getMaxHeight();

      for (int y = max - 1; y >= min; y--) {
         Block block = world.getBlockAt(x, y, z);
         if (!block.getType().isAir()) {
            return Optional.of(standingLocation(player, x, y + 1, z));
         }
      }
      return Optional.empty();
   }

   public static Optional<Location> down(Player player) {
      List<Integer> floors = findLayerFloors(player.getWorld(), player.getLocation().getBlockX(), player.getLocation().getBlockZ());
      if (floors.isEmpty()) {
         return Optional.empty();
      }

      int feetY = player.getLocation().getBlockY();
      Integer target = null;
      for (int i = floors.size() - 1; i >= 0; i--) {
         int floorY = floors.get(i);
         if (floorY < feetY - 1) {
            target = floorY;
            break;
         }
      }
      if (target == null) {
         return Optional.empty();
      }
      return Optional.of(standingLocation(
         player,
         player.getLocation().getBlockX(),
         target + 1,
         player.getLocation().getBlockZ()
      ));
   }

   public static Optional<Location> upper(Player player) {
      World world = player.getWorld();
      int x = player.getLocation().getBlockX();
      int z = player.getLocation().getBlockZ();
      List<Integer> floors = findLayerFloors(world, x, z);
      if (floors.isEmpty()) {
         return Optional.empty();
      }

      int feetY = player.getLocation().getBlockY();
      Integer target = null;
      for (int floorY : floors) {
         if (floorY >= feetY) {
            target = floorY;
            break;
         }
      }
      if (target == null) {
         // Already above every layer floor — go to absolute top if higher.
         return top(player).filter(location -> location.getBlockY() > feetY);
      }
      return Optional.of(standingLocation(player, x, target + 1, z));
   }

   /**
    * Standable floor Y values (solid block Y you stand on), ascending.
    * Floors separated by fewer than 2 air blocks collapse into the higher floor.
    */
   static List<Integer> findLayerFloors(World world, int x, int z) {
      ArrayList<Integer> floors = new ArrayList<>();
      int min = world.getMinHeight();
      int max = world.getMaxHeight();

      Integer lastFloor = null;
      for (int y = min; y < max - 1; y++) {
         Block floor = world.getBlockAt(x, y, z);
         if (floor.getType().isAir()) {
            continue;
         }
         Block feet = world.getBlockAt(x, y + 1, z);
         if (!feet.getType().isAir()) {
            continue;
         }
         if (y + 2 < max && !world.getBlockAt(x, y + 2, z).getType().isAir()) {
            continue;
         }

         if (lastFloor == null) {
            floors.add(y);
            lastFloor = y;
            continue;
         }

         int airGap = y - lastFloor - 1;
         if (airGap >= 2) {
            floors.add(y);
            lastFloor = y;
         } else {
            // Same layer — keep the higher floor.
            floors.set(floors.size() - 1, y);
            lastFloor = y;
         }
      }
      return floors;
   }

   private static Location standingLocation(Player player, int blockX, int feetY, int blockZ) {
      Location current = player.getLocation();
      Location destination = new Location(
         current.getWorld(),
         blockX + 0.5D,
         feetY,
         blockZ + 0.5D,
         current.getYaw(),
         current.getPitch()
      );
      return destination;
   }
}
