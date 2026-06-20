package gg.drak.opendonut.cmi;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

public record CmiHome(
   String name,
   String worldName,
   double x,
   double y,
   double z,
   float pitch,
   float yaw,
   boolean bedHome
) {
   public CmiHome(String name, String worldName, double x, double y, double z, float pitch, float yaw) {
      this(name, worldName, x, y, z, pitch, yaw, false);
   }

   public boolean isBedHome() {
      return bedHome || "bed".equalsIgnoreCase(name) || "b".equalsIgnoreCase(name);
   }

   public Location toLocation() {
      World world = Bukkit.getWorld(worldName);
      if (world == null) {
         return null;
      }
      return new Location(world, x, y, z, yaw, pitch);
   }
}
