package gg.drak.opendonut.back;

import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

/**
 * A back location as it is stored: the world is kept by name so a row survives a
 * world that is unloaded or renamed. The name is resolved to a {@link World}
 * only when the location is actually used, never at load time.
 */
public record StoredLocation(String world, double x, double y, double z, float yaw, float pitch, long createdAt) {
   public static StoredLocation of(Location location) {
      if (location == null || location.getWorld() == null) {
         return null;
      }
      return new StoredLocation(
         location.getWorld().getName(),
         location.getX(),
         location.getY(),
         location.getZ(),
         location.getYaw(),
         location.getPitch(),
         System.currentTimeMillis()
      );
   }

   /** Empty when the world is not currently loaded. */
   public Optional<Location> toLocation() {
      if (world == null || world.isBlank()) {
         return Optional.empty();
      }
      World loaded = Bukkit.getWorld(world);
      if (loaded == null) {
         return Optional.empty();
      }
      return Optional.of(new Location(loaded, x, y, z, yaw, pitch));
   }

   /** True when this points at the same block and world as {@code other}. */
   public boolean sameBlock(StoredLocation other) {
      if (other == null || world == null || !world.equals(other.world)) {
         return false;
      }
      return Math.floor(x) == Math.floor(other.x)
         && Math.floor(y) == Math.floor(other.y)
         && Math.floor(z) == Math.floor(other.z);
   }
}
