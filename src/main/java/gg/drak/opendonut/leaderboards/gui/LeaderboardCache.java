package gg.drak.opendonut.leaderboards.gui;

import gg.drak.opendonut.collections.CollectionCategory;
import gg.drak.opendonut.collections.CollectionDefinition;
import gg.drak.opendonut.collections.CollectionsService;
import gg.drak.opendonut.playtime.PlaytimeLeaderboards;
import gg.drak.opendonut.progression.ProgressionService;
import gg.drak.opendonut.progression.ProgressionStatType;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Preloads and periodically refreshes progression / collections / playtime leaderboards.
 * Individual boards are also re-fetched asynchronously whenever someone opens them.
 */
public final class LeaderboardCache {
   public static final int LIMIT = 100;
   private static final long REFRESH_PERIOD_TICKS = 20L * 180L; // 3 minutes

   public static final String PROGRESSION_STARS = "progression:stars";
   public static final String PROGRESSION_WEIGHTED = "progression:weighted";
   public static final String COLLECTIONS_OVERALL = "collections:overall";
   public static final String PLAYTIME_TOP = "playtime:top";

   private static LeaderboardCache instance;

   private final ConcurrentHashMap<String, List<LeaderboardEntry>> boards = new ConcurrentHashMap<>();
   private final ConcurrentHashMap<String, Boolean> keyRefreshing = new ConcurrentHashMap<>();
   private final AtomicBoolean refreshing = new AtomicBoolean(false);
   private BukkitTask refreshTask;

   private LeaderboardCache() {
   }

   public static LeaderboardCache getInstance() {
      return instance;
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

   /**
    * Starts an immediate async preload and a periodic refresh. Safe to call more than once.
    */
   public static void start(JavaPlugin plugin) {
      if (instance == null) {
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
      Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> this.refreshAll(log));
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
      if (cached != null) {
         return cached;
      }
      return this.loadAndPut(key, loader);
   }

   /**
    * Always runs the loader and stores the result. Returns the fresh rows.
    * Concurrent refreshes for the same key are coalesced (one loader at a time).
    */
   public List<LeaderboardEntry> reload(String key, Supplier<List<LeaderboardEntry>> loader) {
      if (key == null) {
         return loader == null ? List.of() : nullToEmpty(loader.get());
      }
      if (this.keyRefreshing.putIfAbsent(key, Boolean.TRUE) != null) {
         // Another reload is in flight — wait briefly for it, then return whatever is cached.
         List<LeaderboardEntry> waiting = this.awaitKey(key, 2_000L);
         return waiting != null ? waiting : this.getOrLoad(key, loader);
      }
      try {
         return this.loadAndPut(key, loader);
      } finally {
         this.keyRefreshing.remove(key);
      }
   }

   private List<LeaderboardEntry> loadAndPut(String key, Supplier<List<LeaderboardEntry>> loader) {
      List<LeaderboardEntry> loaded = loader == null ? List.of() : nullToEmpty(loader.get());
      // Don't clobber a populated cache with a failed/empty reload.
      if (loaded.isEmpty()) {
         List<LeaderboardEntry> existing = this.get(key);
         if (existing != null && !existing.isEmpty()) {
            return existing;
         }
      }
      this.put(key, loaded);
      return loaded;
   }

   private List<LeaderboardEntry> awaitKey(String key, long timeoutMs) {
      long deadline = System.currentTimeMillis() + timeoutMs;
      while (System.currentTimeMillis() < deadline) {
         if (!this.keyRefreshing.containsKey(key)) {
            return this.get(key);
         }
         try {
            Thread.sleep(25L);
         } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return this.get(key);
         }
      }
      return this.get(key);
   }

   private static List<LeaderboardEntry> nullToEmpty(List<LeaderboardEntry> entries) {
      return entries == null ? List.of() : entries;
   }

   private void refreshAll(boolean log) {
      if (!this.refreshing.compareAndSet(false, true)) {
         return;
      }
      long started = System.currentTimeMillis();
      int count = 0;
      try {
         ProgressionService progression = ProgressionService.getInstance();
         if (progression != null) {
            this.putIfUseful(PROGRESSION_STARS, progression.getStarsLeaderboard(LIMIT));
            count++;
            this.putIfUseful(PROGRESSION_WEIGHTED, progression.getWeightedExperienceLeaderboard(LIMIT));
            count++;
            for (ProgressionStatType type : ProgressionStatType.values()) {
               this.putIfUseful(progressionStatKey(type), progression.getStatLeaderboard(type, LIMIT));
               count++;
            }
         }

         CollectionsService collections = CollectionsService.getInstance();
         if (collections != null) {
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
         }

         this.putIfUseful(PLAYTIME_TOP, PlaytimeLeaderboards.loadTop());
         count++;

         if (log) {
            long elapsed = System.currentTimeMillis() - started;
            Bukkit.getLogger().info("[Leaderboards] Cached " + count + " leaderboard(s) in " + elapsed + "ms.");
         }
      } catch (Exception exception) {
         Bukkit.getLogger().warning("[Leaderboards] Cache refresh failed: " + exception.getMessage());
      } finally {
         this.refreshing.set(false);
      }
   }

   /** Stores rows unless they are empty and a non-empty cache already exists. */
   private void putIfUseful(String key, List<LeaderboardEntry> entries) {
      List<LeaderboardEntry> loaded = nullToEmpty(entries);
      if (loaded.isEmpty()) {
         List<LeaderboardEntry> existing = this.get(key);
         if (existing != null && !existing.isEmpty()) {
            return;
         }
      }
      this.put(key, loaded);
   }
}
