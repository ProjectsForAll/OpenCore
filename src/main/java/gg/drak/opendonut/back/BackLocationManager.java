package gg.drak.opendonut.back;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import skido.oOKoOoOK;

public final class BackLocationManager {
   private static final BackLocationManager INSTANCE = new BackLocationManager();

   private final Map<UUID, Location> previousLocations = new ConcurrentHashMap<>();
   private final Map<UUID, Location> deathLocations = new ConcurrentHashMap<>();
   private final Map<UUID, Location> logoutLocations = new ConcurrentHashMap<>();
   private final Map<UUID, Integer> ignoreNextTeleport = new ConcurrentHashMap<>();
   private final PlayerLocationRepository repository = new PlayerLocationRepository();

   private BackLocationManager() {
   }

   public static BackLocationManager getInstance() {
      return INSTANCE;
   }

   public PlayerLocationRepository repository() {
      return repository;
   }

   public void hydrate(UUID playerId) {
      Map<PlayerLocationRepository.Kind, Location> stored = repository.loadAll(playerId);
      putIfPresent(previousLocations, playerId, stored.get(PlayerLocationRepository.Kind.BACK));
      putIfPresent(deathLocations, playerId, stored.get(PlayerLocationRepository.Kind.DEATH));
      putIfPresent(logoutLocations, playerId, stored.get(PlayerLocationRepository.Kind.LOGOUT));
   }

   public void setPreviousLocation(UUID playerId, Location location) {
      Location stored = store(previousLocations, playerId, location);
      if (stored != null) {
         persistAsync(playerId, PlayerLocationRepository.Kind.BACK, stored);
      }
   }

   public Location getPreviousLocation(UUID playerId) {
      return getOrLoad(previousLocations, playerId, PlayerLocationRepository.Kind.BACK);
   }

   public void clearPreviousLocation(UUID playerId) {
      previousLocations.remove(playerId);
      persistAsyncDelete(playerId, PlayerLocationRepository.Kind.BACK);
   }

   public void setDeathLocation(UUID playerId, Location location) {
      Location stored = store(deathLocations, playerId, location);
      if (stored != null) {
         persistAsync(playerId, PlayerLocationRepository.Kind.DEATH, stored);
      }
   }

   public Location getDeathLocation(UUID playerId) {
      return getOrLoad(deathLocations, playerId, PlayerLocationRepository.Kind.DEATH);
   }

   public void clearDeathLocation(UUID playerId) {
      deathLocations.remove(playerId);
      persistAsyncDelete(playerId, PlayerLocationRepository.Kind.DEATH);
   }

   public void setLogoutLocation(UUID playerId, Location location) {
      Location stored = store(logoutLocations, playerId, location);
      if (stored != null) {
         persistAsync(playerId, PlayerLocationRepository.Kind.LOGOUT, stored);
      }
   }

   public Location getLogoutLocation(UUID playerId) {
      return getOrLoad(logoutLocations, playerId, PlayerLocationRepository.Kind.LOGOUT);
   }

   public Location resolveOfflineLocation(UUID playerId) {
      Location logout = getLogoutLocation(playerId);
      if (logout != null) {
         return logout;
      }
      Location back = getPreviousLocation(playerId);
      if (back != null) {
         return back;
      }
      return getDeathLocation(playerId);
   }

   public void rememberSession(UUID playerId) {
      persistIfPresent(playerId, PlayerLocationRepository.Kind.BACK, previousLocations.get(playerId));
      persistIfPresent(playerId, PlayerLocationRepository.Kind.DEATH, deathLocations.get(playerId));
      previousLocations.remove(playerId);
      deathLocations.remove(playerId);
      logoutLocations.remove(playerId);
      ignoreNextTeleport.remove(playerId);
   }

   public void markIgnoreNextTeleport(UUID playerId) {
      ignoreNextTeleport.merge(playerId, 1, Integer::sum);
   }

   public boolean consumeIgnoreNextTeleport(UUID playerId) {
      Integer remaining = ignoreNextTeleport.get(playerId);
      if (remaining == null || remaining <= 0) {
         ignoreNextTeleport.remove(playerId);
         return false;
      }
      if (remaining == 1) {
         ignoreNextTeleport.remove(playerId);
      } else {
         ignoreNextTeleport.put(playerId, remaining - 1);
      }
      return true;
   }

   private void persistAsync(UUID playerId, PlayerLocationRepository.Kind kind, Location location) {
      oOKoOoOK folia = oOKoOoOK.getInstance();
      if (folia == null) {
         CompletableFuture.runAsync(() -> repository.save(playerId, kind, location));
         return;
      }
      folia.runAsync(() -> repository.save(playerId, kind, location));
   }

   private void persistAsyncDelete(UUID playerId, PlayerLocationRepository.Kind kind) {
      oOKoOoOK folia = oOKoOoOK.getInstance();
      if (folia == null) {
         CompletableFuture.runAsync(() -> repository.delete(playerId, kind));
         return;
      }
      folia.runAsync(() -> repository.delete(playerId, kind));
   }

   private void persistIfPresent(UUID playerId, PlayerLocationRepository.Kind kind, Location location) {
      if (location != null && location.getWorld() != null) {
         persistAsync(playerId, kind, location.clone());
      }
   }

   private static Location store(Map<UUID, Location> map, UUID playerId, Location location) {
      if (location == null || location.getWorld() == null) {
         return null;
      }
      Location clone = location.clone();
      map.put(playerId, clone);
      return clone;
   }

   private Location getOrLoad(Map<UUID, Location> map, UUID playerId, PlayerLocationRepository.Kind kind) {
      Location location = map.get(playerId);
      if (location != null) {
         return location.clone();
      }
      Location loaded = repository.load(playerId, kind).orElse(null);
      if (loaded == null) {
         return null;
      }
      map.put(playerId, loaded.clone());
      return loaded.clone();
   }

   private static void putIfPresent(Map<UUID, Location> map, UUID playerId, Location location) {
      if (location != null && location.getWorld() != null) {
         map.put(playerId, location.clone());
      }
   }
}
