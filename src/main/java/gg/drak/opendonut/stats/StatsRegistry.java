package gg.drak.opendonut.stats;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.collections.CollectionCategory;
import gg.drak.opendonut.collections.CollectionDefinition;
import gg.drak.opendonut.collections.CollectionsRepository;
import gg.drak.opendonut.collections.CollectionsService;
import gg.drak.opendonut.leaderboards.gui.LeaderboardCache;
import gg.drak.opendonut.leaderboards.gui.LeaderboardEntry;
import gg.drak.opendonut.progression.ProgressionRepository;
import gg.drak.opendonut.progression.ProgressionPlayerData;
import gg.drak.opendonut.progression.ProgressionStatType;
import gg.drak.opendonut.progression.SkillType;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.ToDoubleFunction;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * In-memory master store of {@link StatsContainer}s. GUIs and leaderboards read only from here.
 */
public final class StatsRegistry {
   private static final long REFRESH_PERIOD_TICKS = 20L * 60L;
   private static final long SAVE_PERIOD_TICKS = 400L;
   public static final int LEADERBOARD_LIMIT = 100;

   private static StatsRegistry instance;

   private final ConcurrentHashMap<UUID, StatsContainer> containers = new ConcurrentHashMap<>();
   private final ProgressionRepository progressionRepository;
   private final CollectionsRepository collectionsRepository;
   private final ExecutorService executor;
   private final java.util.Set<UUID> loadingPlayers = ConcurrentHashMap.newKeySet();
   private final ConcurrentHashMap<UUID, CopyOnWriteArrayList<Runnable>> loadCallbacks = new ConcurrentHashMap<>();
   private final AtomicBoolean refreshing = new AtomicBoolean(false);
   private final AtomicBoolean loading = new AtomicBoolean(false);
   private volatile boolean closed;
   private volatile boolean ready;
   private BukkitTask refreshTask;
   private BukkitTask saveTask;

   private StatsRegistry() {
      this.progressionRepository = new ProgressionRepository();
      this.collectionsRepository = new CollectionsRepository();
      AtomicInteger threadNumber = new AtomicInteger();
      ThreadFactory factory = runnable -> {
         Thread thread = new Thread(runnable, "opendonut-stats-" + threadNumber.incrementAndGet());
         thread.setDaemon(true);
         return thread;
      };
      this.executor = Executors.newCachedThreadPool(factory);
   }

   public static StatsRegistry get() {
      return instance;
   }

   public static void start(JavaPlugin plugin) {
      if (plugin == null) {
         return;
      }
      if (instance == null || instance.closed || instance.executor.isShutdown()) {
         instance = new StatsRegistry();
      }
      instance.schedule(plugin);
      instance.refreshAsync(true);
   }

   public static void resetForPluginReload() {
      StatsRegistry registry = instance;
      if (registry != null) {
         registry.shutdown();
      }
   }

   private void schedule(JavaPlugin plugin) {
      if (this.refreshTask != null) {
         this.refreshTask.cancel();
      }
      if (this.saveTask != null) {
         this.saveTask.cancel();
      }
      this.closed = false;
      this.refreshTask = Bukkit.getScheduler().runTaskTimerAsynchronously(
         plugin,
         () -> this.refreshAll(false),
         REFRESH_PERIOD_TICKS,
         REFRESH_PERIOD_TICKS
      );
      this.saveTask = Bukkit.getScheduler().runTaskTimerAsynchronously(
         plugin,
         this::saveDirty,
         SAVE_PERIOD_TICKS,
         SAVE_PERIOD_TICKS
      );
   }

   public void refreshAsync(boolean log) {
      if (this.closed) {
         return;
      }
      this.executor.execute(() -> this.refreshAll(log));
   }

   public void execute(Runnable task) {
      if (task == null || this.closed || this.executor.isShutdown()) {
         return;
      }
      this.executor.execute(task);
   }

   public boolean isReady() {
      return this.ready && !this.closed;
   }

   public StatsContainer get(UUID uuid) {
      return uuid == null ? null : this.containers.get(uuid);
   }

   public StatsContainer getOrCreate(UUID uuid, String name) {
      if (uuid == null) {
         return null;
      }
      return this.containers.computeIfAbsent(uuid, id -> new StatsContainer(id, name == null ? "" : name));
   }

   public Collection<StatsContainer> all() {
      return List.copyOf(this.containers.values());
   }

   public Map<UUID, String> listPlayers() {
      LinkedHashMap<UUID, String> names = new LinkedHashMap<>();
      for (StatsContainer container : this.containers.values()) {
         names.put(container.getUuid(), container.getName());
      }
      return names;
   }

   public void ensureLoadedAsync(UUID uuid, String name, Runnable onReady) {
      if (uuid == null) {
         return;
      }
      StatsContainer container = this.getOrCreate(uuid, name);
      if (name != null && !name.isBlank()) {
         container.setName(name);
      }
      if (container.isHydrated()) {
         if (onReady != null) {
            onReady.run();
         }
         return;
      }
      if (onReady != null) {
         this.loadCallbacks.computeIfAbsent(uuid, ignored -> new CopyOnWriteArrayList<>()).add(onReady);
      }
      if (!this.loadingPlayers.add(uuid)) {
         return;
      }
      this.executor.execute(() -> {
         try {
            synchronized (container) {
               if (!container.isHydrated()) {
                  this.loadOne(container);
                  this.overlayVanilla(container);
                  container.setHydrated(true);
               }
            }
         } finally {
            this.loadingPlayers.remove(uuid);
            CopyOnWriteArrayList<Runnable> callbacks = this.loadCallbacks.remove(uuid);
            if (callbacks != null) {
               for (Runnable callback : callbacks) {
                  callback.run();
               }
            }
            StatsGuiRefresh.notifyTarget(uuid);
         }
      });
   }

   private void shutdown() {
      this.closed = true;
      this.ready = false;
      if (this.refreshTask != null) {
         this.refreshTask.cancel();
         this.refreshTask = null;
      }
      if (this.saveTask != null) {
         this.saveTask.cancel();
         this.saveTask = null;
      }
      try {
         this.saveDirty();
      } catch (Exception exception) {
         Bukkit.getLogger().warning("[Stats] Failed to save on shutdown: " + exception.getMessage());
      }
      this.executor.shutdownNow();
   }

   private void refreshAll(boolean log) {
      if (this.closed) {
         return;
      }
      if (!this.refreshing.compareAndSet(false, true)) {
         return;
      }
      long started = System.currentTimeMillis();
      try {
         if (!this.ready) {
            this.loadAllFromDatabase();
            this.ready = true;
         }
         this.ensureOnlinePlayers();
         this.overlayVanillaAll();
         this.rebuildLeaderboards();
         if (log) {
            long elapsed = System.currentTimeMillis() - started;
            Bukkit.getLogger().info(
               "[Stats] Cached " + this.containers.size() + " player container(s) and leaderboards in " + elapsed + "ms."
            );
         }
         StatsGuiRefresh.notifyAllOpen();
      } catch (Exception exception) {
         if (!this.closed) {
            Bukkit.getLogger().warning("[Stats] Refresh failed: " + exception.getMessage());
         }
      } finally {
         this.refreshing.set(false);
      }
   }

   private void loadAllFromDatabase() {
      if (!this.loading.compareAndSet(false, true)) {
         return;
      }
      try {
         CompletableFuture<Map<UUID, ProgressionRepository.PlayerIndexEntry>> progressionPlayersFuture =
            CompletableFuture.supplyAsync(this.progressionRepository::loadPlayerIndex, this.executor);
         CompletableFuture<Map<UUID, Map<ProgressionStatType, Double>>> statsFuture =
            CompletableFuture.supplyAsync(this.progressionRepository::loadAllStats, this.executor);
         CompletableFuture<Map<UUID, Map<SkillType, Double>>> skillsFuture =
            CompletableFuture.supplyAsync(this.progressionRepository::loadAllSkills, this.executor);
         CompletableFuture<CollectionsRepository.CollectionLoadResult> collectionsFuture =
            CompletableFuture.supplyAsync(this.collectionsRepository::loadAllData, this.executor);
         CompletableFuture<Map<UUID, java.util.Set<String>>> claimsFuture =
            CompletableFuture.supplyAsync(this.collectionsRepository::loadAllClaims, this.executor);
         CompletableFuture.allOf(
            progressionPlayersFuture, statsFuture, skillsFuture, collectionsFuture, claimsFuture
         ).join();

         Map<UUID, ProgressionRepository.PlayerIndexEntry> progressionPlayers = progressionPlayersFuture.join();
         Map<UUID, String> names = new LinkedHashMap<>();
         for (Map.Entry<UUID, ProgressionRepository.PlayerIndexEntry> entry : progressionPlayers.entrySet()) {
            names.put(entry.getKey(), entry.getValue().name());
         }
         CollectionsRepository.CollectionLoadResult collectionData = collectionsFuture.join();
         collectionData.players().forEach(names::putIfAbsent);

         Map<UUID, Map<ProgressionStatType, Double>> stats = statsFuture.join();
         Map<UUID, Map<SkillType, Double>> skills = skillsFuture.join();
         Map<UUID, Map<String, Long>> collections = collectionData.amounts();
         Map<UUID, java.util.Set<String>> claims = claimsFuture.join();

         // Skill-only and claim-only rows still identify players and must be
         // represented in the shared cache as well.
         HashSet<UUID> playerIds = new HashSet<>();
         playerIds.addAll(names.keySet());
         playerIds.addAll(stats.keySet());
         playerIds.addAll(skills.keySet());
         playerIds.addAll(collections.keySet());
         playerIds.addAll(claims.keySet());

         for (UUID uuid : playerIds) {
            String name = names.getOrDefault(uuid, uuid.toString());
            StatsContainer container = this.getOrCreate(uuid, name);
            synchronized (container) {
               if (container.isHydrated()) {
                  continue;
               }
               container.setName(name);
               ProgressionRepository.PlayerIndexEntry playerIndex = progressionPlayers.get(uuid);
               if (playerIndex != null) {
                  container.setLastStarLevel(playerIndex.lastStarLevel());
               }
               container.applyProgression(stats.get(uuid), false);
               container.applySkills(skills.get(uuid));
               container.applyCollections(collections.get(uuid));
               java.util.Set<String> playerClaims = claims.get(uuid);
               if (playerClaims != null) {
                  container.setClaims(playerClaims);
               } else {
                  container.setClaims(java.util.Set.of());
               }
               container.markClean();
               container.setHydrated(true);
            }
         }

         this.ensureOnlinePlayers();
      } finally {
         this.loading.set(false);
      }
   }

   private void loadOne(StatsContainer container) {
      if (container == null || container.isHydrated()) {
         return;
      }
      UUID uuid = container.getUuid();
      this.progressionRepository.loadInto(container);
      container.applyCollections(this.collectionsRepository.loadAll(uuid));
      if (!container.isClaimsLoaded()) {
         container.setClaims(this.collectionsRepository.loadClaims(uuid));
      }
      container.markClean();
      container.setHydrated(true);
   }

   private void ensureOnlinePlayers() {
      for (Player online : Bukkit.getOnlinePlayers()) {
         StatsContainer container = this.getOrCreate(online.getUniqueId(), online.getName());
         container.setName(online.getName());
      }
   }

   private void overlayVanillaAll() {
      boolean progression = VanillaStatsConfig.useProgressionVanillaStats();
      boolean collections = VanillaStatsConfig.useCollectionsVanillaStats();
      if (!progression && !collections) {
         return;
      }
      for (StatsContainer container : this.containers.values()) {
         if (this.closed) {
            return;
         }
         this.overlayVanilla(container);
      }
   }

   private void overlayVanilla(StatsContainer container) {
      if (container == null) {
         return;
      }
      boolean progression = VanillaStatsConfig.useProgressionVanillaStats();
      boolean collections = VanillaStatsConfig.useCollectionsVanillaStats();
      if (!progression && !collections) {
         container.markVanillaRefreshed();
         return;
      }

      Player online = Bukkit.getPlayer(container.getUuid());
      OfflinePlayer player = online != null ? online : Bukkit.getOfflinePlayer(container.getUuid());
      if (player.getName() != null && !player.getName().isBlank()) {
         container.setName(player.getName());
      }

      if (progression) {
         container.applyProgressionReadThrough(VanillaProgressionSync.compute(player), true);
      }
      if (collections) {
         container.applyCollectionsReadThrough(VanillaCollectionsSync.compute(player));
      }
      container.markVanillaRefreshed();
   }

   public void saveDirty() {
      if (this.closed && this.containers.isEmpty()) {
         return;
      }
      for (StatsContainer container : this.containers.values()) {
         if (!container.isDirty()) {
            continue;
         }
         this.saveContainer(container, false, false);
      }
   }

   public void saveOne(UUID uuid) {
      this.saveOne(uuid, false, false);
   }

   /** Persist selected read-through counters for an explicit admin sync. */
   public void saveOne(UUID uuid, boolean forceProgression, boolean forceCollections) {
      StatsContainer container = this.get(uuid);
      if (container == null || !shouldPersist(container.isDirty(), forceProgression, forceCollections)) {
         return;
      }
      this.saveContainer(container, forceProgression, forceCollections);
   }

   static boolean shouldPersist(boolean dirty, boolean forceProgression, boolean forceCollections) {
      return dirty || forceProgression || forceCollections;
   }

   /** Persist all cached counters, including read-through values. */
   public void saveOne(UUID uuid, boolean forceAll) {
      this.saveOne(uuid, forceAll, forceAll);
   }

   private boolean saveContainer(StatsContainer container, boolean forceProgression, boolean forceCollections) {
      boolean progressionSaved;
      if (!forceProgression && VanillaStatsConfig.useProgressionVanillaStats()) {
         progressionSaved = this.progressionRepository.saveSkillsAndName(new ProgressionPlayerData(container));
      } else {
         progressionSaved = this.progressionRepository.save(container);
      }

      // Read-through collection values must never be copied into OpenDonut's
      // collection table. An empty snapshot is still a successful no-op.
      boolean collectionsSaved = !forceCollections && VanillaStatsConfig.useCollectionsVanillaStats()
         || this.collectionsRepository.saveAll(
            container.getUuid(), container.getName(), container.collectionSnapshot()
         );
      if (progressionSaved && collectionsSaved) {
         container.markClean();
         return true;
      }
      return false;
   }

   public void rebuildLeaderboards() {
      LeaderboardCache cache = LeaderboardCache.getInstance();
      if (cache == null) {
         return;
      }
      cache.put(LeaderboardCache.PROGRESSION_STARS, this.starsLeaderboard(LEADERBOARD_LIMIT));
      cache.put(LeaderboardCache.PROGRESSION_WEIGHTED, this.weightedLeaderboard(LEADERBOARD_LIMIT));
      for (ProgressionStatType type : ProgressionStatType.values()) {
         cache.put(LeaderboardCache.progressionStatKey(type), this.statLeaderboard(type, LEADERBOARD_LIMIT));
      }

      CollectionsService collections = CollectionsService.getInstance();
      cache.put(LeaderboardCache.COLLECTIONS_OVERALL, this.collectionsOverall(LEADERBOARD_LIMIT));
      if (collections != null) {
         for (CollectionCategory category : CollectionCategory.values()) {
            if (category == CollectionCategory.BOSS
               && collections.getConfig().getDefinitions(category).isEmpty()) {
               continue;
            }
            cache.put(LeaderboardCache.collectionsCategoryKey(category), this.collectionsCategory(category, LEADERBOARD_LIMIT));
         }
         for (CollectionDefinition definition : collections.getConfig().getDefinitionsById().values()) {
            cache.put(LeaderboardCache.collectionsIdKey(definition.id()), this.collectionBoard(definition.id(), LEADERBOARD_LIMIT));
         }
      }
   }

   public List<LeaderboardEntry> starsLeaderboard(int limit) {
      return this.rank(limit, container -> (double) StarsFormula.starsFromTotalXp(container.totalWeightedXp()));
   }

   public List<LeaderboardEntry> weightedLeaderboard(int limit) {
      return this.rank(limit, StatsContainer::totalWeightedXp);
   }

   public List<LeaderboardEntry> statLeaderboard(ProgressionStatType type, int limit) {
      if (type == null) {
         return List.of();
      }
      return this.rank(limit, container -> container.getProgression(type));
   }

   public List<LeaderboardEntry> collectionsOverall(int limit) {
      return this.rank(limit, container -> (double) container.totalCollected());
   }

   public List<LeaderboardEntry> collectionsCategory(CollectionCategory category, int limit) {
      CollectionsService service = CollectionsService.getInstance();
      if (service == null || category == null) {
         return List.of();
      }
      ArrayList<String> ids = new ArrayList<>();
      for (CollectionDefinition definition : service.getConfig().getDefinitions(category)) {
         ids.add(definition.id());
      }
      return this.rank(limit, container -> (double) container.totalCollected(ids));
   }

   public List<LeaderboardEntry> collectionBoard(String collectionId, int limit) {
      if (collectionId == null || collectionId.isBlank()) {
         return List.of();
      }
      return this.rank(limit, container -> (double) container.getCollection(collectionId));
   }

   private List<LeaderboardEntry> rank(int limit, ToDoubleFunction<StatsContainer> scoreOf) {
      if (limit <= 0 || scoreOf == null) {
         return List.of();
      }
      ArrayList<LeaderboardEntry> scored = new ArrayList<>();
      for (StatsContainer container : this.containers.values()) {
         double score = scoreOf.applyAsDouble(container);
         if (score <= 0.0D) {
            continue;
         }
         scored.add(LeaderboardEntry.of(0, container.getUuid(), container.getName(), score));
      }
      scored.sort((left, right) -> {
         int byScore = Double.compare(right.score(), left.score());
         if (byScore != 0) {
            return byScore;
         }
         return left.playerName().compareToIgnoreCase(right.playerName());
      });
      int size = Math.min(limit, scored.size());
      ArrayList<LeaderboardEntry> ranked = new ArrayList<>(size);
      for (int index = 0; index < size; index++) {
         LeaderboardEntry entry = scored.get(index);
         ranked.add(new LeaderboardEntry(
            index + 1,
            entry.uuid(),
            entry.playerName(),
            entry.score(),
            entry.scoreLabel()
         ));
      }
      return ranked;
   }
}
