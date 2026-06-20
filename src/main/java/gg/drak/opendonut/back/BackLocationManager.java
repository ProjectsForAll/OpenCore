package gg.drak.opendonut.back;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;

public final class BackLocationManager {
   private static final BackLocationManager INSTANCE = new BackLocationManager();

   private final Map<UUID, Location> previousLocations = new ConcurrentHashMap<>();
   private final Map<UUID, Location> deathLocations = new ConcurrentHashMap<>();
   private final Set<UUID> ignoreNextTeleport = ConcurrentHashMap.newKeySet();

   private BackLocationManager() {
   }

   public static BackLocationManager getInstance() {
      return INSTANCE;
   }

   public void setPreviousLocation(UUID playerId, Location location) {
      if (location == null || location.getWorld() == null) {
         return;
      }
      previousLocations.put(playerId, location.clone());
   }

   public Location getPreviousLocation(UUID playerId) {
      Location location = previousLocations.get(playerId);
      return location == null ? null : location.clone();
   }

   public void clearPreviousLocation(UUID playerId) {
      previousLocations.remove(playerId);
   }

   public void setDeathLocation(UUID playerId, Location location) {
      if (location == null || location.getWorld() == null) {
         return;
      }
      deathLocations.put(playerId, location.clone());
   }

   public Location getDeathLocation(UUID playerId) {
      Location location = deathLocations.get(playerId);
      return location == null ? null : location.clone();
   }

   public void clearDeathLocation(UUID playerId) {
      deathLocations.remove(playerId);
   }

   public void clearPlayer(UUID playerId) {
      previousLocations.remove(playerId);
      deathLocations.remove(playerId);
      ignoreNextTeleport.remove(playerId);
   }

   public void markIgnoreNextTeleport(UUID playerId) {
      ignoreNextTeleport.add(playerId);
   }

   public boolean consumeIgnoreNextTeleport(UUID playerId) {
      return ignoreNextTeleport.remove(playerId);
   }
}
