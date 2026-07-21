package gg.drak.opendonut.collections;

import java.util.ArrayList;
import java.util.List;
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

   public CollectionsConfig getConfig() {
      return this.config;
   }

   public void reloadConfig() {
      this.config = CollectionsConfig.load();
   }

   public boolean setAmount(UUID uuid, String playerName, String collectionId, long amount) {
      if (uuid == null || collectionId == null || this.config.getDefinition(collectionId) == null) {
         return false;
      }
      long safe = Math.max(0L, amount);
      ConcurrentHashMap<String, Long> playerData = this.cache.computeIfAbsent(uuid, ignored -> new ConcurrentHashMap<>());
      playerData.put(collectionId, safe);
      if (!this.repository.setAmount(uuid, playerName == null ? "" : playerName, collectionId, safe)) {
         return false;
      }
      return true;
   }

   public void loadPlayer(UUID uuid) {
      this.cache.put(uuid, new ConcurrentHashMap<>(this.repository.loadAll(uuid)));
   }

   public void unloadPlayer(UUID uuid) {
      this.cache.remove(uuid);
   }

   public long getAmount(UUID uuid, String collectionId) {
      ConcurrentHashMap<String, Long> playerData = this.cache.get(uuid);
      if (playerData != null) {
         return playerData.getOrDefault(collectionId, 0L);
      }
      return this.repository.getAmount(uuid, collectionId);
   }

   public long getAmount(UUID uuid, CollectionDefinition definition) {
      return this.getAmount(uuid, definition.id());
   }

   public int getTier(UUID uuid, CollectionDefinition definition) {
      return definition.getTier(this.getAmount(uuid, definition));
   }

   public void increment(Player player, String collectionId, long delta) {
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
      int maxed = 0;
      for (CollectionDefinition definition : this.config.getDefinitionsById().values()) {
         if (definition.isMaxed(this.getAmount(uuid, definition))) {
            maxed++;
         }
      }
      return maxed;
   }

   public int countMaxed(CollectionCategory category, UUID uuid) {
      int maxed = 0;
      for (CollectionDefinition definition : this.config.getDefinitions(category)) {
         if (definition.isMaxed(this.getAmount(uuid, definition))) {
            maxed++;
         }
      }
      return maxed;
   }

   /** Total items collected across all collections (used for land scoring). */
   public long getTotalCollected(UUID uuid) {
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
