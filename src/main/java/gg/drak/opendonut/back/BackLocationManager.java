package gg.drak.opendonut.back;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import skido.oOKoOoOK;

public final class BackLocationManager {
   private static final BackLocationManager INSTANCE = new BackLocationManager();
   /** How long a queued /back teleport may go unmatched before it stops suppressing recording. */
   private static final long IGNORE_EXPIRY_MILLIS = 5_000L;

   private final Map<UUID, Deque<StoredLocation>> history = new ConcurrentHashMap<>();
   private final Map<UUID, Location> deathLocations = new ConcurrentHashMap<>();
   private final Map<UUID, Location> logoutLocations = new ConcurrentHashMap<>();
   private final Map<UUID, Long> ignoreNextTeleport = new ConcurrentHashMap<>();
   private final PlayerLocationRepository repository = new PlayerLocationRepository();
   private final BackHistoryRepository historyRepository = new BackHistoryRepository();

   private BackLocationManager() {
   }

   public static BackLocationManager getInstance() {
      return INSTANCE;
   }

   public PlayerLocationRepository repository() {
      return repository;
   }

   public BackHistoryRepository historyRepository() {
      return historyRepository;
   }

   /** Maximum number of back locations kept per player. */
   public static int historySize() {
      return BackConfig.historySize();
   }

   /**
    * Loads a stored locations off the server thread and publishes them into the
    * in-memory caches when they arrive.
    */
   public void hydrate(UUID playerId) {
      runAsync(() -> {
         List<StoredLocation> stored = historyRepository.load(playerId, historySize());
         Map<PlayerLocationRepository.Kind, Location> legacy = repository.loadAll(playerId);

         Deque<StoredLocation> loaded = new ArrayDeque<>(stored);
         if (loaded.isEmpty()) {
            // Pre-history rows only ever held a single back location.
            StoredLocation legacyBack = StoredLocation.of(legacy.get(PlayerLocationRepository.Kind.BACK));
            if (legacyBack != null) {
               loaded.add(legacyBack);
            }
         }
         history.put(playerId, loaded);

         putIfPresent(deathLocations, playerId, legacy.get(PlayerLocationRepository.Kind.DEATH));
         putIfPresent(logoutLocations, playerId, legacy.get(PlayerLocationRepository.Kind.LOGOUT));
      });
   }

   /** Pushes {@code location} onto the front of the back history. */
   public void setPreviousLocation(UUID playerId, Location location) {
      StoredLocation stored = StoredLocation.of(location);
      if (stored == null) {
         return;
      }
      pushHistory(playerId, stored);
   }

   /** The most recent back location, or {@code null} if there is none. */
   public Location getPreviousLocation(UUID playerId) {
      return getBackLocation(playerId, 1).orElse(null);
   }

   /**
    * The {@code depth}-th most recent back location, 1 being the newest. Reads
    * only the in-memory history, so it never touches the database on the caller
    * thread; use {@link #loadHistory(UUID)} for offline players.
    */
   public Optional<Location> getBackLocation(UUID playerId, int depth) {
      List<StoredLocation> entries = historyOf(playerId);
      if (depth < 1 || depth > entries.size()) {
         return Optional.empty();
      }
      return entries.get(depth - 1).toLocation();
   }

   /** In-memory history, newest first. Empty for a player who has not been hydrated. */
   public List<StoredLocation> historyOf(UUID playerId) {
      Deque<StoredLocation> entries = history.get(playerId);
      if (entries == null || entries.isEmpty()) {
         return Collections.emptyList();
      }
      return new ArrayList<>(entries);
   }

   /**
    * Reads history straight from the database. Must be called off the server
    * thread; use it for offline players whose history is not cached.
    */
   public List<StoredLocation> loadHistory(UUID playerId) {
      List<StoredLocation> cached = historyOf(playerId);
      if (!cached.isEmpty()) {
         return cached;
      }
      List<StoredLocation> stored = historyRepository.load(playerId, historySize());
      if (!stored.isEmpty()) {
         return stored;
      }
      return repository.load(playerId, PlayerLocationRepository.Kind.BACK)
         .map(StoredLocation::of)
         .map(List::of)
         .orElse(Collections.emptyList());
   }

   /** Drops the newest history entry, e.g. after a {@code /back} consumed it. */
   public void clearPreviousLocation(UUID playerId) {
      Deque<StoredLocation> entries = history.get(playerId);
      if (entries != null) {
         entries.pollFirst();
      }
      persistHistory(playerId);
   }

   public void setDeathLocation(UUID playerId, Location location) {
      Location stored = store(deathLocations, playerId, location);
      if (stored != null) {
         persistAsync(playerId, PlayerLocationRepository.Kind.DEATH, stored);
      }
   }

   public Location getDeathLocation(UUID playerId) {
      Location location = deathLocations.get(playerId);
      return location == null ? null : location.clone();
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
      Location location = logoutLocations.get(playerId);
      return location == null ? null : location.clone();
   }

   /**
    * Best-known position of an offline player. Reads the database when nothing is
    * cached, so callers must be off the server thread.
    */
   public Location resolveOfflineLocation(UUID playerId) {
      Location logout = getLogoutLocation(playerId);
      if (logout != null) {
         return logout;
      }
      Location stored = repository.load(playerId, PlayerLocationRepository.Kind.LOGOUT).orElse(null);
      if (stored != null) {
         return stored;
      }
      for (StoredLocation entry : loadHistory(playerId)) {
         Location resolved = entry.toLocation().orElse(null);
         if (resolved != null) {
            return resolved;
         }
      }
      Location death = getDeathLocation(playerId);
      if (death != null) {
         return death;
      }
      return repository.load(playerId, PlayerLocationRepository.Kind.DEATH).orElse(null);
   }

   /** Flushes a leaving player state and drops their in-memory entries. */
   public void rememberSession(UUID playerId) {
      persistHistory(playerId);
      persistIfPresent(playerId, PlayerLocationRepository.Kind.DEATH, deathLocations.get(playerId));
      history.remove(playerId);
      deathLocations.remove(playerId);
      logoutLocations.remove(playerId);
      ignoreNextTeleport.remove(playerId);
   }

   /**
    * Suppresses recording for the next teleport. The mark expires on its own so a
    * teleport that never fires an event cannot swallow a later, legitimate one.
    */
   public void markIgnoreNextTeleport(UUID playerId) {
      ignoreNextTeleport.put(playerId, System.currentTimeMillis());
   }

   public boolean consumeIgnoreNextTeleport(UUID playerId) {
      Long markedAt = ignoreNextTeleport.remove(playerId);
      return markedAt != null && System.currentTimeMillis() - markedAt <= IGNORE_EXPIRY_MILLIS;
   }

   /**
    * Records a back location for a player who may be offline, so an offline
    * teleport still leaves them somewhere to return to.
    */
   public void pushOfflineHistory(UUID playerId, Location location) {
      StoredLocation stored = StoredLocation.of(location);
      if (stored == null) {
         return;
      }
      Deque<StoredLocation> cached = history.get(playerId);
      if (cached != null) {
         pushHistory(playerId, stored);
         return;
      }
      runAsync(() -> {
         List<StoredLocation> current = new ArrayList<>(loadHistory(playerId));
         if (!current.isEmpty() && stored.sameBlock(current.get(0))) {
            return;
         }
         current.add(0, stored);
         List<StoredLocation> trimmed = new ArrayList<>(current.subList(0, Math.min(current.size(), historySize())));
         historyRepository.replace(playerId, trimmed);
         repository.save(playerId, PlayerLocationRepository.Kind.BACK, location);
      });
   }

   private void pushHistory(UUID playerId, StoredLocation stored) {
      Deque<StoredLocation> entries = history.computeIfAbsent(playerId, ignored -> new ArrayDeque<>());
      synchronized (entries) {
         if (stored.sameBlock(entries.peekFirst())) {
            return;
         }
         entries.addFirst(stored);
         while (entries.size() > historySize()) {
            entries.pollLast();
         }
      }
      persistHistory(playerId);
   }

   /** Writes the whole in-memory history plus the slot-1 mirror row, off-thread. */
   private void persistHistory(UUID playerId) {
      List<StoredLocation> snapshot = historyOf(playerId);
      runAsync(() -> {
         historyRepository.replace(playerId, snapshot);
         if (snapshot.isEmpty()) {
            repository.delete(playerId, PlayerLocationRepository.Kind.BACK);
            return;
         }
         // Kind.BACK stays a mirror of slot 1 for readers that predate the history table.
         snapshot.get(0).toLocation().ifPresent(
            location -> repository.save(playerId, PlayerLocationRepository.Kind.BACK, location)
         );
      });
   }

   private void persistAsync(UUID playerId, PlayerLocationRepository.Kind kind, Location location) {
      runAsync(() -> repository.save(playerId, kind, location));
   }

   private void persistAsyncDelete(UUID playerId, PlayerLocationRepository.Kind kind) {
      runAsync(() -> repository.delete(playerId, kind));
   }

   private void persistIfPresent(UUID playerId, PlayerLocationRepository.Kind kind, Location location) {
      if (location != null && location.getWorld() != null) {
         persistAsync(playerId, kind, location.clone());
      }
   }

   private static void runAsync(Runnable task) {
      oOKoOoOK folia = oOKoOoOK.getInstance();
      if (folia == null) {
         CompletableFuture.runAsync(task);
         return;
      }
      folia.runAsync(task);
   }

   private static Location store(Map<UUID, Location> map, UUID playerId, Location location) {
      if (location == null || location.getWorld() == null) {
         return null;
      }
      Location clone = location.clone();
      map.put(playerId, clone);
      return clone;
   }

   private static void putIfPresent(Map<UUID, Location> map, UUID playerId, Location location) {
      if (location != null && location.getWorld() != null) {
         map.put(playerId, location.clone());
      }
   }
}
