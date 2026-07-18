package gg.drak.opendonut.claims;

import org.bukkit.Chunk;
import org.bukkit.Location;

public final class ClaimChunk {
   private final String world;
   private final int x;
   private final int z;
   private final String teamName;

   public ClaimChunk(String world, int x, int z, String teamName) {
      this.world = world;
      this.x = x;
      this.z = z;
      this.teamName = teamName;
   }

   public String getWorld() {
      return this.world;
   }

   public int getX() {
      return this.x;
   }

   public int getZ() {
      return this.z;
   }

   public String getTeamName() {
      return this.teamName;
   }

   public static ClaimChunk fromLocation(Location location, String teamName) {
      Chunk chunk = location.getChunk();
      return new ClaimChunk(chunk.getWorld().getName(), chunk.getX(), chunk.getZ(), teamName);
   }

   public static String key(String world, int x, int z) {
      return world + ":" + x + ":" + z;
   }

   public String key() {
      return key(this.world, this.x, this.z);
   }
}
