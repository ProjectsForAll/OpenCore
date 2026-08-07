package gg.drak.opendonut.collections;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.karma.KarmaService;
import gg.drak.opendonut.stats.PlayerStatsMiddleware;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToLongFunction;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class CollectionsService {
   private static CollectionsService instance;

   private final CollectionsRepository repository;
   private volatile CollectionsConfig config;
   private final ConcurrentHashMap<UUID, ConcurrentHashMap<String, Long>> cache = new ConcurrentHashMap<>();
   private final ConcurrentHashMap<UUID, Set<String>> claimsCache = new ConcurrentHashMap<>();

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
      this.claimsCache.put(uuid, ConcurrentHashMap.newKeySet());
      this.claimsCache.get(uuid).addAll(this.repository.loadClaims(uuid));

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
      this.claimsCache.remove(uuid);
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

   public boolean isClaimed(UUID uuid, String collectionId, int tier) {
      if (uuid == null || collectionId == null || tier < 1) {
         return false;
      }
      Set<String> claims = this.claimsCache.get(uuid);
      if (claims == null) {
         claims = this.repository.loadClaims(uuid);
         this.claimsCache.put(uuid, ConcurrentHashMap.newKeySet());
         this.claimsCache.get(uuid).addAll(claims);
         claims = this.claimsCache.get(uuid);
      }
      return claims.contains(CollectionsRepository.claimKey(collectionId, tier));
   }

   public int countUnclaimedRewards(UUID uuid) {
      if (uuid == null || !this.config.tierRewardsEnabled()) {
         return 0;
      }
      int unclaimed = 0;
      for (CollectionDefinition definition : this.config.getDefinitionsById().values()) {
         unclaimed += this.countUnclaimedForCollection(uuid, definition);
      }
      return unclaimed;
   }

   public int countUnclaimedForCollection(UUID uuid, CollectionDefinition definition) {
      if (uuid == null || definition == null || !this.config.tierRewardsEnabled()) {
         return 0;
      }
      int completed = definition.getTier(this.getAmount(uuid, definition));
      int unclaimed = 0;
      for (int level = 1; level <= completed; level++) {
         if (!this.isClaimed(uuid, definition.id(), level)) {
            unclaimed++;
         }
      }
      return unclaimed;
   }

   public CollectionsNotifier.UnclaimedReward findFirstUnclaimed(UUID uuid) {
      if (uuid == null || !this.config.tierRewardsEnabled()) {
         return null;
      }
      for (CollectionDefinition definition : this.config.getDefinitionsById().values()) {
         int completed = definition.getTier(this.getAmount(uuid, definition));
         for (int level = 1; level <= completed; level++) {
            if (!this.isClaimed(uuid, definition.id(), level)) {
               return new CollectionsNotifier.UnclaimedReward(definition.id(), level);
            }
         }
      }
      return null;
   }

   public enum ClaimResult {
      SUCCESS,
      DISABLED,
      LOCKED,
      ALREADY_CLAIMED,
      KARMA_UNAVAILABLE,
      FAILED
   }

   public ClaimResult claimTierReward(Player player, String collectionId, int tier) {
      if (player == null || collectionId == null || tier < 1) {
         return ClaimResult.FAILED;
      }
      if (!this.config.tierRewardsEnabled()) {
         return ClaimResult.DISABLED;
      }

      CollectionDefinition definition = this.config.getDefinition(collectionId);
      if (definition == null || tier > definition.tiers().length) {
         return ClaimResult.FAILED;
      }

      long amount = this.getAmount(player.getUniqueId(), definition);
      if (amount < definition.getTierThreshold(tier)) {
         return ClaimResult.LOCKED;
      }
      if (this.isClaimed(player.getUniqueId(), collectionId, tier)) {
         return ClaimResult.ALREADY_CLAIMED;
      }

      KarmaService karmaService = KarmaService.getInstance();
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (karmaService == null || core == null || !core.isFeatureEnabled("features.karma-enabled")) {
         return ClaimResult.KARMA_UNAVAILABLE;
      }

      long karma = this.config.karmaForLevel(tier);
      if (!this.repository.tryClaimTier(player.getUniqueId(), collectionId, tier, karma)) {
         // Race: another claim won, or DB error — refresh claim cache from DB.
         this.claimsCache.put(player.getUniqueId(), ConcurrentHashMap.newKeySet());
         this.claimsCache.get(player.getUniqueId()).addAll(this.repository.loadClaims(player.getUniqueId()));
         return this.isClaimed(player.getUniqueId(), collectionId, tier)
            ? ClaimResult.ALREADY_CLAIMED
            : ClaimResult.FAILED;
      }

      Set<String> claims = this.claimsCache.computeIfAbsent(player.getUniqueId(), ignored -> ConcurrentHashMap.newKeySet());
      claims.add(CollectionsRepository.claimKey(collectionId, tier));

      if (karma > 0L && !karmaService.addKarma(player.getUniqueId(), player.getName(), karma)) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[Collections] Claimed " + collectionId + " level " + tier
               + " for " + player.getName() + " but failed to grant " + karma + " karma."
         );
      }

      player.sendMessage(LegacyColors.color(
         "#00FC88Claimed Level #FFFFFF" + tier
            + " #00FC88of #FFED6A" + definition.displayName()
            + " #00FC88(+#FFFFFF" + karma + " karma#00FC88)"
      ));
      return ClaimResult.SUCCESS;
   }

   public List<LeaderboardEntry> getLeaderboard(String collectionId, int limit) {
      return this.repository.getLeaderboard(collectionId, limit);
   }

   public List<gg.drak.opendonut.leaderboards.gui.LeaderboardEntry> getOverallLeaderboard(int limit) {
      if (PlayerStatsMiddleware.get().useVanillaCollections()) {
         return this.buildVanillaLeaderboard(limit, uuid -> PlayerStatsMiddleware.get().getTotalCollected(uuid));
      }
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
      if (ids.isEmpty()) {
         return List.of();
      }
      if (PlayerStatsMiddleware.get().useVanillaCollections()) {
         return this.buildVanillaLeaderboard(limit, uuid -> {
            long total = 0L;
            for (String id : ids) {
               total += PlayerStatsMiddleware.get().getCollectionAmount(uuid, id);
            }
            return total;
         });
      }
      return this.repository.getIdsLeaderboard(ids, limit);
   }

   public List<gg.drak.opendonut.leaderboards.gui.LeaderboardEntry> getCollectionBoardEntries(
      String collectionId, int limit
   ) {
      if (collectionId == null || collectionId.isBlank()) {
         return List.of();
      }
      if (PlayerStatsMiddleware.get().useVanillaCollections()) {
         return this.buildVanillaLeaderboard(
            limit,
            uuid -> PlayerStatsMiddleware.get().getCollectionAmount(uuid, collectionId)
         );
      }
      return this.repository.getCollectionLeaderboardEntries(collectionId, limit);
   }

   /**
    * Vanilla mode never writes collection amounts to the DB, so /clb must rank from
    * live Bukkit statistics for known + online players instead of stale SQL rows.
    */
   private List<gg.drak.opendonut.leaderboards.gui.LeaderboardEntry> buildVanillaLeaderboard(
      int limit, ToLongFunction<UUID> scoreOf
   ) {
      if (limit <= 0) {
         return List.of();
      }

      LinkedHashMap<UUID, String> candidates = new LinkedHashMap<>(this.repository.listAllPlayers());
      for (Player online : Bukkit.getOnlinePlayers()) {
         candidates.put(online.getUniqueId(), online.getName());
      }

      ArrayList<gg.drak.opendonut.leaderboards.gui.LeaderboardEntry> scored = new ArrayList<>(candidates.size());
      for (Map.Entry<UUID, String> entry : candidates.entrySet()) {
         long score = scoreOf.applyAsLong(entry.getKey());
         if (score <= 0L) {
            continue;
         }
         scored.add(gg.drak.opendonut.leaderboards.gui.LeaderboardEntry.of(
            0, entry.getKey(), entry.getValue(), score
         ));
      }

      scored.sort((left, right) -> {
         int byScore = Double.compare(right.score(), left.score());
         if (byScore != 0) {
            return byScore;
         }
         return left.playerName().compareToIgnoreCase(right.playerName());
      });

      int size = Math.min(limit, scored.size());
      ArrayList<gg.drak.opendonut.leaderboards.gui.LeaderboardEntry> ranked = new ArrayList<>(size);
      for (int index = 0; index < size; index++) {
         gg.drak.opendonut.leaderboards.gui.LeaderboardEntry entry = scored.get(index);
         ranked.add(new gg.drak.opendonut.leaderboards.gui.LeaderboardEntry(
            index + 1,
            entry.uuid(),
            entry.playerName(),
            entry.score(),
            entry.scoreLabel()
         ));
      }
      return ranked;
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

      CollectionDefinition definition = this.config.getDefinition(collectionId);
      UUID uuid = player.getUniqueId();
      ConcurrentHashMap<String, Long> playerData = this.cache.computeIfAbsent(uuid, ignored -> new ConcurrentHashMap<>());
      long previous = playerData.getOrDefault(collectionId, 0L);
      long updated = playerData.merge(collectionId, delta, Long::sum);

      if (!this.repository.increment(uuid, player.getName(), collectionId, delta)) {
         playerData.put(collectionId, updated - delta);
         return;
      }

      if (definition != null && this.config.tierRewardsEnabled()) {
         int oldTier = definition.getTier(previous);
         int newTier = definition.getTier(updated);
         for (int level = oldTier + 1; level <= newTier; level++) {
            CollectionsNotifier.notifyTierCompleted(player, definition, level);
         }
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
