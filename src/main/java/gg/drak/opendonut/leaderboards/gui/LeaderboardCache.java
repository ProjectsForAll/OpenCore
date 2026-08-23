package gg.drak.opendonut.leaderboards.gui;

import gg.drak.opendonut.collections.CollectionCategory;
import gg.drak.opendonut.collections.CollectionDefinition;
import gg.drak.opendonut.collections.CollectionsService;
import gg.drak.opendonut.playtime.PlaytimeLeaderboards;
import gg.drak.opendonut.progression.ProgressionService;
import gg.drak.opendonut.progression.ProgressionStatType;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Preloads and periodically refreshes progression / collections / playtime leaderboards.
 * Board opens load on a dedicated executor so they are never stuck behind the full refresh.
 */
public final class LeaderboardCache {
   public static final int LIMIT = 100;
   private static final long REFRESH_PERIOD_TICKS = 20L * 60L;

   public static final String PROGRESSION_STARS = "progression:stars";
   public static final String PROGRESSION_WEIGHTED = "progression:weighted";
   public static final String COLLECTIONS_OVERALL = "collections:overall";
   public static final String PLAYTIME_TOP = "playtime:top";

   private static LeaderboardCache instance;

   private final ConcurrentHashMap<String, List<LeaderboardEntry>> boards = new ConcurrentHashMap<>();
   private final AtomicBoolean refreshing = new AtomicBoolean(false);
   private final ExecutorService loadExecutor;
   private BukkitTask refreshTask;
   private volatile boolean closed;

   private LeaderboardCache() {
      AtomicInteger threadNumber = new AtomicInteger();
      ThreadFactory factory = runnable -> {
         Thread thread = new Thread(runnable, "opendonut-leaderboard-" + threadNumber.incrementAndGet());
         thread.setDaemon(true);
         return thread;
      };
      this.loadExecutor = Executors.newCachedThreadPool(factory);
   }

   public static LeaderboardCache getInstance() {
      return instance;
   }

   /**
    * Stops all cache work owned by the current plugin lifecycle. PlugMan can
    * disable and re-enable the same classloader, so leaving this executor or
    * timer alive causes old refreshes to run against a closed database.
    */
   public static void resetForPluginReload() {
      LeaderboardCache cache = instance;
      if (cache != null) {
         cache.shutdown();
      }
   }

   public static String progressionStatKey(ProgressionStatType type) {
      return "progression:stat:" + type.name();
   }

   public static String collectionsCategoryKey(CollectionCategory category) {
      return "collections:category:" + category.name();
   }

   public static String collectionsIdKey(String collectionId) {
      return "collections:id:" + collectionId;
   }

   /** Run a leaderboard load off the Bukkit async pool (avoids queueing behind refreshAll). */
   public static void loadAsync(Runnable task) {
      LeaderboardCache cache = instance;
      if (cache != null) {
         if (!cache.closed && !cache.loadExecutor.isShutdown()) {
            cache.loadExecutor.execute(task);
         }
         return;
      }
      JavaPlugin plugin = gg.drak.opendonut.DonutSMPCore.getInstance();
      if (plugin != null && plugin.isEnabled()) {
         Bukkit.getScheduler().runTaskAsynchronously(plugin, task);
      }
   }

   /**
    * Starts an immediate async preload and a periodic refresh. Safe to call more than once.
    */
   public static void start(JavaPlugin plugin) {
      if (instance == null || instance.closed || instance.loadExecutor.isShutdown()) {
         instance = new LeaderboardCache();
      }
      instance.schedule(plugin);
      instance.refreshAsync(plugin, true);
   }

   private void schedule(JavaPlugin plugin) {
      if (this.refreshTask != null) {
         this.refreshTask.cancel();
      }
      this.refreshTask = Bukkit.getScheduler().runTaskTimerAsynchronously(
         plugin,
         () -> this.refreshAll(false),
         REFRESH_PERIOD_TICKS,
         REFRESH_PERIOD_TICKS
      );
   }

   public void refreshAsync(JavaPlugin plugin, boolean log) {
      if (this.closed) {
         return;
      }
      loadAsync(() -> this.refreshAll(log));
   }

   private void shutdown() {
      this.closed = true;
      if (this.refreshTask != null) {
         this.refreshTask.cancel();
         this.refreshTask = null;
      }
      this.loadExecutor.shutdownNow();
   }

   public List<LeaderboardEntry> get(String key) {
      if (key == null) {
         return null;
      }
      List<LeaderboardEntry> entries = this.boards.get(key);
      return entries == null ? null : List.copyOf(entries);
   }

   public void put(String key, List<LeaderboardEntry> entries) {
      if (key == null) {
         return;
      }
      this.boards.put(key, entries == null ? List.of() : List.copyOf(entries));
   }

   /**
    * Returns cached rows when present; otherwise loads, stores, and returns.
    */
   public List<LeaderboardEntry> getOrLoad(String key, Supplier<List<LeaderboardEntry>> loader) {
      List<LeaderboardEntry> cached = this.get(key);
      if (cached != null && !cached.isEmpty()) {
         return cached;
      }
      List<LeaderboardEntry> loaded = loader == null ? List.of() : nullToEmpty(loader.get());
      this.put(key, loaded);
      return loaded;
   }

   /**
    * Always runs the loader and stores the result when useful.
    */
   public List<LeaderboardEntry> reload(String key, Supplier<List<LeaderboardEntry>> loader) {
      List<LeaderboardEntry> loaded = loader == null ? List.of() : nullToEmpty(loader.get());
      if (key != null) {
         if (!loaded.isEmpty()) {
            this.put(key, loaded);
         } else {
            List<LeaderboardEntry> existing = this.get(key);
            if (existing == null || existing.isEmpty()) {
               this.put(key, loaded);
            } else {
               return existing;
            }
         }
      }
      return loaded;
   }

   private static List<LeaderboardEntry> nullToEmpty(List<LeaderboardEntry> entries) {
      return entries == null ? List.of() : entries;
   }

   private void refreshAll(boolean log) {
      if (this.closed) {
         return;
      }
      if (!this.refreshing.compareAndSet(false, true)) {
         return;
      }
      long started = System.currentTimeMillis();
      int count = 0;
      try {
         count += this.refreshProgression();
         if (this.closed) {
            return;
         }
         count += this.refreshCollections();
         if (this.closed) {
            return;
         }
         count += this.refreshPlaytime();
         if (this.closed) {
            return;
         }
         count += this.refreshServerBoards();

         if (log) {
            long elapsed = System.currentTimeMillis() - started;
            Bukkit.getLogger().info("[Leaderboards] Cached " + count + " leaderboard(s) in " + elapsed + "ms.");
         }
      } catch (Exception exception) {
         if (!this.closed) {
            Bukkit.getLogger().warning("[Leaderboards] Cache refresh failed: " + exception.getMessage());
         }
      } finally {
         this.refreshing.set(false);
      }
   }

   private int refreshProgression() {
      int count = 0;
      try {
         gg.drak.opendonut.stats.StatsRegistry registry = gg.drak.opendonut.stats.StatsRegistry.get();
         if (registry != null && registry.isReady()) {
            this.putIfUseful(PROGRESSION_STARS, registry.starsLeaderboard(LIMIT));
            count++;
            this.putIfUseful(PROGRESSION_WEIGHTED, registry.weightedLeaderboard(LIMIT));
            count++;
            for (ProgressionStatType type : ProgressionStatType.values()) {
               this.putIfUseful(progressionStatKey(type), registry.statLeaderboard(type, LIMIT));
               count++;
            }
            return count;
         }
         ProgressionService progression = ProgressionService.getInstance();
         if (progression == null) {
            return 0;
         }
         this.putIfUseful(PROGRESSION_STARS, progression.getStarsLeaderboard(LIMIT));
         count++;
         this.putIfUseful(PROGRESSION_WEIGHTED, progression.getWeightedExperienceLeaderboard(LIMIT));
         count++;
         for (ProgressionStatType type : ProgressionStatType.values()) {
            this.putIfUseful(progressionStatKey(type), progression.getStatLeaderboard(type, LIMIT));
            count++;
         }
      } catch (Exception exception) {
         if (!this.closed) {
            Bukkit.getLogger().warning("[Leaderboards] Progression cache refresh failed: " + exception.getMessage());
         }
      }
      return count;
   }

   private int refreshCollections() {
      int count = 0;
      try {
         gg.drak.opendonut.stats.StatsRegistry registry = gg.drak.opendonut.stats.StatsRegistry.get();
         if (registry != null && registry.isReady()) {
            this.putIfUseful(COLLECTIONS_OVERALL, registry.collectionsOverall(LIMIT));
            count++;
            CollectionsService collections = CollectionsService.getInstance();
            if (collections != null) {
               for (CollectionCategory category : CollectionCategory.values()) {
                  if (category == CollectionCategory.BOSS
                     && collections.getConfig().getDefinitions(category).isEmpty()) {
                     continue;
                  }
                  this.putIfUseful(collectionsCategoryKey(category), registry.collectionsCategory(category, LIMIT));
                  count++;
               }
               for (CollectionDefinition definition : collections.getConfig().getDefinitionsById().values()) {
                  this.putIfUseful(collectionsIdKey(definition.id()), registry.collectionBoard(definition.id(), LIMIT));
                  count++;
               }
            }
            return count;
         }
         CollectionsService collections = CollectionsService.getInstance();
         if (collections == null) {
            return 0;
         }
         this.putIfUseful(COLLECTIONS_OVERALL, collections.getOverallLeaderboard(LIMIT));
         count++;
         for (CollectionCategory category : CollectionCategory.values()) {
            if (category == CollectionCategory.BOSS
               && collections.getConfig().getDefinitions(category).isEmpty()) {
               continue;
            }
            this.putIfUseful(collectionsCategoryKey(category), collections.getCategoryLeaderboard(category, LIMIT));
            count++;
         }
         for (CollectionDefinition definition : collections.getConfig().getDefinitionsById().values()) {
            this.putIfUseful(
               collectionsIdKey(definition.id()),
               collections.getCollectionBoardEntries(definition.id(), LIMIT)
            );
            count++;
         }
      } catch (Exception exception) {
         if (!this.closed) {
            Bukkit.getLogger().warning("[Leaderboards] Collections cache refresh failed: " + exception.getMessage());
         }
      }
      return count;
   }

   private int refreshPlaytime() {
      try {
         this.putIfUseful(PLAYTIME_TOP, PlaytimeLeaderboards.loadTop());
         return 1;
      } catch (Exception exception) {
         if (!this.closed) {
            Bukkit.getLogger().warning("[Leaderboards] Playtime cache refresh failed: " + exception.getMessage());
         }
         return 0;
      }
   }

   private int refreshServerBoards() {
      int count = 0;
      for (ServerLeaderboardType type : ServerLeaderboardType.values()) {
         try {
            this.putIfUseful(type.cacheKey(), ServerLeaderboards.load(type));
            count++;
         } catch (Exception exception) {
            if (!this.closed) {
               Bukkit.getLogger().warning(
                  "[Leaderboards] Server board " + type.name() + " refresh failed: " + exception.getMessage()
               );
            }
         }
      }
      return count;
   }

   /** Stores rows unless they are empty and a non-empty cache already exists. */
   private void putIfUseful(String key, List<LeaderboardEntry> entries) {
      List<LeaderboardEntry> loaded = nullToEmpty(entries);
      if (loaded.isEmpty()) {
         List<LeaderboardEntry> existing = this.get(key);
         if (existing != null && !existing.isEmpty()) {
            return;
         }
         // Do not cache a cold empty miss — keep the key absent so opens show "Loading..."
         // and hit the database instead of a permanent blank board.
         return;
      }
      this.put(key, loaded);
   }
}
