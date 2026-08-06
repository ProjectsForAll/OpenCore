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
 * Preloads and periodically refreshes progression / collections / playtime leaderboards
 * so GUI opens do not hit the database on the critical path.
 */
public final class LeaderboardCache {
   public static final int LIMIT = 100;
   private static final long REFRESH_PERIOD_TICKS = 20L * 120L; // 2 minutes

   public static final String PROGRESSION_STARS = "progression:stars";
   public static final String PROGRESSION_WEIGHTED = "progression:weighted";
   public static final String COLLECTIONS_OVERALL = "collections:overall";
   public static final String PLAYTIME_TOP = "playtime:top";

   private static LeaderboardCache instance;

   private final ConcurrentHashMap<String, List<LeaderboardEntry>> boards = new ConcurrentHashMap<>();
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
      List<LeaderboardEntry> loaded = loader == null ? List.of() : loader.get();
      if (loaded == null) {
         loaded = List.of();
      }
      this.put(key, loaded);
      return loaded;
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
            this.put(PROGRESSION_STARS, progression.getStarsLeaderboard(LIMIT));
            count++;
            this.put(PROGRESSION_WEIGHTED, progression.getWeightedExperienceLeaderboard(LIMIT));
            count++;
            for (ProgressionStatType type : ProgressionStatType.values()) {
               this.put(progressionStatKey(type), progression.getStatLeaderboard(type, LIMIT));
               count++;
            }
         }

         CollectionsService collections = CollectionsService.getInstance();
         if (collections != null) {
            this.put(COLLECTIONS_OVERALL, collections.getOverallLeaderboard(LIMIT));
            count++;
            for (CollectionCategory category : CollectionCategory.values()) {
               this.put(collectionsCategoryKey(category), collections.getCategoryLeaderboard(category, LIMIT));
               count++;
            }
            for (CollectionDefinition definition : collections.getConfig().getDefinitionsById().values()) {
               this.put(collectionsIdKey(definition.id()), collections.getCollectionBoardEntries(definition.id(), LIMIT));
               count++;
            }
         }

         this.put(PLAYTIME_TOP, PlaytimeLeaderboards.loadTop());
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
}
