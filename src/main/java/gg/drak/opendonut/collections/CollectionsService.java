package gg.drak.opendonut.collections;

import gg.drak.opendonut.stats.PlayerStatsMiddleware;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;

public final class CollectionsService {
   private static CollectionsService instance;

   private final CollectionsRepository repository;
   private volatile CollectionsConfig config;
   private final ConcurrentHashMap<UUID, ConcurrentHashMap<String, Long>> cache = new ConcurrentHashMap<>();

   public CollectionsService(CollectionsRepository repository, CollectionsConfig config) {
      this.repository = repository;
      this.config = config;
      instance = this;
   }

   public static CollectionsService getInstance() {
      return instance;
   }

   public Map<UUID, String> listAllPlayers() {
      return this.repository.listAllPlayers();
   }

   public CollectionsConfig getConfig() {
      return this.config;
   }

   public void reloadConfig() {
      this.config = CollectionsConfig.load();
   }

   public boolean setAmount(UUID uuid, String playerName, String collectionId, long amount) {
      return PlayerStatsMiddleware.get().setCollectionAmount(uuid, playerName, collectionId, amount);
   }

   public void loadPlayer(UUID uuid) {
      if (uuid == null) {
         return;
      }
      if (PlayerStatsMiddleware.get().useVanillaCollections()) {
         // Vanilla mode is read-through — do not cache empty maps that would shadow DB reads
         // if the setting is toggled off mid-session without a reload.
         this.cache.remove(uuid);
         return;
      }
      this.cache.put(uuid, new ConcurrentHashMap<>(this.repository.loadAll(uuid)));
   }

   public void unloadPlayer(UUID uuid) {
      this.cache.remove(uuid);
   }

   public long getAmount(UUID uuid, String collectionId) {
      return PlayerStatsMiddleware.get().getCollectionAmount(uuid, collectionId);
   }

   public long getAmount(UUID uuid, CollectionDefinition definition) {
      return this.getAmount(uuid, definition.id());
   }

   public int getTier(UUID uuid, CollectionDefinition definition) {
      return definition.getTier(this.getAmount(uuid, definition));
   }

   public void increment(Player player, String collectionId, long delta) {
      PlayerStatsMiddleware.get().addCollectionAmount(player, collectionId, delta);
   }

   public List<LeaderboardEntry> getLeaderboard(String collectionId, int limit) {
      return this.repository.getLeaderboard(collectionId, limit);
   }

   public List<gg.drak.opendonut.leaderboards.gui.LeaderboardEntry> getOverallLeaderboard(int limit) {
      return this.repository.getOverallLeaderboard(limit);
   }

   public List<gg.drak.opendonut.leaderboards.gui.LeaderboardEntry> getCategoryLeaderboard(
      CollectionCategory category, int limit
   ) {
      if (category == null) {
         return List.of();
      }
      List<String> ids = new ArrayList<>();
      for (CollectionDefinition definition : this.config.getDefinitions(category)) {
         ids.add(definition.id());
      }
      return this.repository.getIdsLeaderboard(ids, limit);
   }

   public List<gg.drak.opendonut.leaderboards.gui.LeaderboardEntry> getCollectionBoardEntries(
      String collectionId, int limit
   ) {
      return this.repository.getCollectionLeaderboardEntries(collectionId, limit);
   }

   public int countMaxed(UUID uuid) {
      return this.getProgress(uuid).maxedCollections();
   }

   public int countMaxed(CollectionCategory category, UUID uuid) {
      return this.getProgress(category, uuid).maxedCollections();
   }

   /**
    * Aggregate progress for the player across all collections.
    * Tier completion is the primary progress signal (not only fully-maxed collections).
    */
   public Progress getProgress(UUID uuid) {
      return this.computeProgress(this.config.getDefinitionsById().values(), uuid);
   }

   public Progress getProgress(CollectionCategory category, UUID uuid) {
      return this.computeProgress(this.config.getDefinitions(category), uuid);
   }

   private Progress computeProgress(Iterable<CollectionDefinition> definitions, UUID uuid) {
      int collections = 0;
      int maxed = 0;
      int completedTiers = 0;
      int totalTiers = 0;
      int started = 0;

      for (CollectionDefinition definition : definitions) {
         collections++;
         long amount = this.getAmount(uuid, definition);
         int tier = definition.getTier(amount);
         completedTiers += tier;
         totalTiers += definition.tiers().length;
         if (amount > 0L) {
            started++;
         }
         if (definition.isMaxed(amount)) {
            maxed++;
         }
      }

      return new Progress(collections, maxed, started, completedTiers, totalTiers);
   }

   public record Progress(
      int totalCollections,
      int maxedCollections,
      int startedCollections,
      int completedTiers,
      int totalTiers
   ) {
      public int tierPercent() {
         return CollectionsFormat.percent(this.completedTiers, this.totalTiers);
      }

      public int maxedPercent() {
         return CollectionsFormat.percent(this.maxedCollections, this.totalCollections);
      }
   }

   public long getTotalCollected(UUID uuid) {
      return PlayerStatsMiddleware.get().getTotalCollected(uuid);
   }

   // ── DB backend used only by PlayerStatsMiddleware ─────────────────────────

   public long dbGetAmount(UUID uuid, String collectionId) {
      ConcurrentHashMap<String, Long> playerData = this.cache.get(uuid);
      if (playerData != null) {
         return playerData.getOrDefault(collectionId, 0L);
      }
      return this.repository.getAmount(uuid, collectionId);
   }

   public boolean dbSetAmount(UUID uuid, String playerName, String collectionId, long amount) {
      if (uuid == null || collectionId == null || this.config.getDefinition(collectionId) == null) {
         return false;
      }
      long safe = Math.max(0L, amount);
      ConcurrentHashMap<String, Long> playerData = this.cache.computeIfAbsent(uuid, ignored -> new ConcurrentHashMap<>());
      playerData.put(collectionId, safe);
      return this.repository.setAmount(uuid, playerName == null ? "" : playerName, collectionId, safe);
   }

   public void dbIncrement(Player player, String collectionId, long delta) {
      if (player == null || delta <= 0L || this.config.getDefinition(collectionId) == null) {
         return;
      }

      UUID uuid = player.getUniqueId();
      ConcurrentHashMap<String, Long> playerData = this.cache.computeIfAbsent(uuid, ignored -> new ConcurrentHashMap<>());
      long updated = playerData.merge(collectionId, delta, Long::sum);

      if (!this.repository.increment(uuid, player.getName(), collectionId, delta)) {
         playerData.put(collectionId, updated - delta);
      }
   }

   public long dbGetTotalCollected(UUID uuid) {
      long total = 0L;
      ConcurrentHashMap<String, Long> playerData = this.cache.get(uuid);
      if (playerData != null) {
         for (long amount : playerData.values()) {
            total += amount;
         }
         return total;
      }
      for (CollectionDefinition definition : this.config.getDefinitionsById().values()) {
         total += this.repository.getAmount(uuid, definition.id());
      }
      return total;
   }

   public record LeaderboardEntry(int rank, UUID uuid, String playerName, long amount) {
   }
}
