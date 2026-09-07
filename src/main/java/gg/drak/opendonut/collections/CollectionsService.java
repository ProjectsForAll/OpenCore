package gg.drak.opendonut.collections;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.karma.KarmaService;
import gg.drak.opendonut.stats.PlayerStatsMiddleware;
import gg.drak.opendonut.stats.StatsContainer;
import gg.drak.opendonut.stats.StatsGuiRefresh;
import gg.drak.opendonut.stats.StatsRegistry;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.entity.Player;

public final class CollectionsService {
   private static CollectionsService instance;

   private final CollectionsRepository repository;
   private volatile CollectionsConfig config;

   public CollectionsService(CollectionsRepository repository, CollectionsConfig config) {
      this.repository = repository;
      this.config = config;
      instance = this;
   }

   public static CollectionsService getInstance() {
      return instance;
   }

   public Map<UUID, String> listAllPlayers() {
      StatsRegistry registry = StatsRegistry.get();
      return registry == null ? this.repository.listAllPlayers() : registry.listPlayers();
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
      StatsRegistry registry = StatsRegistry.get();
      if (registry == null) {
         return;
      }
      // Claims and amounts are loaded off the server thread with the shared
      // per-player hydration path. This also coalesces duplicate join/GUI loads.
      registry.ensureLoadedAsync(uuid, "", null);
   }

   public void unloadPlayer(UUID uuid) {
      StatsRegistry registry = StatsRegistry.get();
      if (registry != null) {
         registry.saveOne(uuid);
      }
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
      StatsRegistry registry = StatsRegistry.get();
      StatsContainer container = registry == null ? null : registry.getOrCreate(uuid, "");
      if (container == null) {
         return false;
      }
      if (!container.isClaimsLoaded()) {
         return false;
      }
      return container.isClaimed(CollectionsRepository.claimKey(collectionId, tier));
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
         StatsRegistry registry = StatsRegistry.get();
         StatsContainer container = registry == null ? null : registry.getOrCreate(player.getUniqueId(), player.getName());
         if (container != null) {
            container.setClaims(this.repository.loadClaims(player.getUniqueId()));
         }
         return this.isClaimed(player.getUniqueId(), collectionId, tier)
            ? ClaimResult.ALREADY_CLAIMED
            : ClaimResult.FAILED;
      }

      StatsRegistry registry = StatsRegistry.get();
      StatsContainer container = registry == null ? null : registry.getOrCreate(player.getUniqueId(), player.getName());
      if (container != null) {
         container.addClaim(CollectionsRepository.claimKey(collectionId, tier));
      }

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
      StatsRegistry registry = StatsRegistry.get();
      List<gg.drak.opendonut.leaderboards.gui.LeaderboardEntry> rows = registry == null
         ? List.of()
         : registry.collectionBoard(collectionId, limit);
      ArrayList<LeaderboardEntry> entries = new ArrayList<>(rows.size());
      for (gg.drak.opendonut.leaderboards.gui.LeaderboardEntry entry : rows) {
         entries.add(new LeaderboardEntry(
            entry.rank(),
            entry.uuid(),
            entry.playerName(),
            (long) Math.round(entry.score())
         ));
      }
      return entries;
   }

   public List<gg.drak.opendonut.leaderboards.gui.LeaderboardEntry> getOverallLeaderboard(int limit) {
      StatsRegistry registry = StatsRegistry.get();
      return registry == null ? List.of() : registry.collectionsOverall(limit);
   }

   public List<gg.drak.opendonut.leaderboards.gui.LeaderboardEntry> getCategoryLeaderboard(
      CollectionCategory category, int limit
   ) {
      StatsRegistry registry = StatsRegistry.get();
      return registry == null ? List.of() : registry.collectionsCategory(category, limit);
   }

   public List<gg.drak.opendonut.leaderboards.gui.LeaderboardEntry> getCollectionBoardEntries(
      String collectionId, int limit
   ) {
      StatsRegistry registry = StatsRegistry.get();
      return registry == null ? List.of() : registry.collectionBoard(collectionId, limit);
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
      StatsRegistry registry = StatsRegistry.get();
      StatsContainer container = registry == null ? null : registry.get(uuid);
      return container == null ? 0L : container.getCollection(collectionId);
   }

   public boolean dbSetAmount(UUID uuid, String playerName, String collectionId, long amount) {
      if (uuid == null || collectionId == null || this.config.getDefinition(collectionId) == null) {
         return false;
      }
      StatsRegistry registry = StatsRegistry.get();
      StatsContainer container = registry == null ? null : registry.getOrCreate(uuid, playerName);
      if (container == null) {
         return false;
      }
      container.setName(playerName);
      container.setCollection(collectionId, amount);
      StatsGuiRefresh.notifyTarget(uuid);
      return true;
   }

   public void dbIncrement(Player player, String collectionId, long delta) {
      if (player == null || delta <= 0L || this.config.getDefinition(collectionId) == null) {
         return;
      }

      CollectionDefinition definition = this.config.getDefinition(collectionId);
      StatsRegistry registry = StatsRegistry.get();
      StatsContainer container = registry == null
         ? null
         : registry.getOrCreate(player.getUniqueId(), player.getName());
      if (container == null) {
         return;
      }

      long previous = container.getCollection(collectionId);
      long updated = container.addCollection(collectionId, delta);

      if (definition != null && this.config.tierRewardsEnabled()) {
         int oldTier = definition.getTier(previous);
         int newTier = definition.getTier(updated);
         for (int level = oldTier + 1; level <= newTier; level++) {
            CollectionsNotifier.notifyTierCompleted(player, definition, level);
         }
      }
      StatsGuiRefresh.notifyTarget(player.getUniqueId());
   }

   public long dbGetTotalCollected(UUID uuid) {
      StatsRegistry registry = StatsRegistry.get();
      StatsContainer container = registry == null ? null : registry.get(uuid);
      return container == null ? 0L : container.totalCollected();
   }

   public record LeaderboardEntry(int rank, UUID uuid, String playerName, long amount) {
   }
}
