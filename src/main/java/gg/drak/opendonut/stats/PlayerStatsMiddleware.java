package gg.drak.opendonut.stats;

import gg.drak.opendonut.collections.CollectionsService;
import gg.drak.opendonut.progression.ProgressionService;
import gg.drak.opendonut.progression.ProgressionStatType;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Sole gateway for progression counters and collection amounts.
 *
 * <p>Reads and writes go through {@link StatsRegistry}. Vanilla statistics are copied
 * into each {@link StatsContainer} on a background refresh — never on GUI open.
 */
public final class PlayerStatsMiddleware {
   private static final PlayerStatsMiddleware INSTANCE = new PlayerStatsMiddleware();

   private PlayerStatsMiddleware() {
   }

   public static PlayerStatsMiddleware get() {
      return INSTANCE;
   }

   public boolean useVanillaProgression() {
      return VanillaStatsConfig.useProgressionVanillaStats();
   }

   public boolean useVanillaCollections() {
      return VanillaStatsConfig.useCollectionsVanillaStats();
   }

   private StatsContainer container(UUID uuid) {
      StatsRegistry registry = StatsRegistry.get();
      return registry == null ? null : registry.get(uuid);
   }

   private StatsContainer containerOrCreate(UUID uuid, String name) {
      StatsRegistry registry = StatsRegistry.get();
      return registry == null ? null : registry.getOrCreate(uuid, name);
   }

   // ── Progression counters ──────────────────────────────────────────────────

   public double getProgressionStat(UUID uuid, ProgressionStatType type) {
      if (uuid == null || type == null) {
         return 0.0D;
      }
      StatsContainer container = this.container(uuid);
      return container == null ? 0.0D : container.getProgression(type);
   }

   public Map<ProgressionStatType, Double> getAllProgressionStats(UUID uuid) {
      EnumMap<ProgressionStatType, Double> values = new EnumMap<>(ProgressionStatType.class);
      if (uuid == null) {
         return values;
      }
      StatsContainer container = this.container(uuid);
      if (container != null) {
         values.putAll(container.progressionSnapshot());
         return values;
      }
      for (ProgressionStatType type : ProgressionStatType.values()) {
         values.put(type, 0.0D);
      }
      return values;
   }

   public void addProgressionStat(UUID uuid, String name, ProgressionStatType type, double amount) {
      if (amount == 0.0D || type == null || uuid == null) {
         return;
      }
      if (this.useVanillaProgression() && !type.isAlwaysTracked()) {
         return;
      }
      StatsContainer container = this.containerOrCreate(uuid, name);
      if (container != null) {
         container.setName(name);
         container.addProgression(type, amount);
      }
   }

   public void setProgressionStat(UUID uuid, String name, ProgressionStatType type, double value) {
      if (type == null || uuid == null) {
         return;
      }
      if (this.useVanillaProgression() && !type.isAlwaysTracked()) {
         return;
      }
      StatsContainer container = this.containerOrCreate(uuid, name);
      if (container != null) {
         container.setName(name);
         container.setProgression(type, value);
      }
   }

   public void removeProgressionStat(UUID uuid, String name, ProgressionStatType type, double amount) {
      if (amount == 0.0D || type == null || uuid == null) {
         return;
      }
      if (this.useVanillaProgression() && !type.isAlwaysTracked()) {
         return;
      }
      StatsContainer container = this.containerOrCreate(uuid, name);
      if (container != null) {
         container.setName(name);
         container.setProgression(type, Math.max(0.0D, container.getProgression(type) - amount));
      }
   }

   // ── Derived stars / XP ────────────────────────────────────────────────────

   public double getTotalWeightedXp(UUID uuid) {
      if (uuid == null) {
         return 0.0D;
      }
      StatsContainer container = this.container(uuid);
      return container == null ? 0.0D : container.totalWeightedXp();
   }

   public long getStars(UUID uuid) {
      return StarsFormula.starsFromTotalXp(this.getTotalWeightedXp(uuid));
   }

   public double getXpIntoCurrentStar(UUID uuid) {
      return StarsFormula.xpIntoCurrentStar(this.getTotalWeightedXp(uuid));
   }

   public double getXpNeededForNextStar(UUID uuid) {
      return StarsFormula.costForNextStar(this.getStars(uuid));
   }

   public double getStarProgress(UUID uuid) {
      return StarsFormula.progressToNextStar(this.getTotalWeightedXp(uuid));
   }

   /** Notify once when the derived star level changes above the persisted baseline. */
   public void notifyStarUpsIfNeeded(UUID uuid) {
      if (uuid == null) {
         return;
      }
      ProgressionService service = ProgressionService.getInstance();
      if (service == null) {
         return;
      }
      Player player = Bukkit.getPlayer(uuid);
      if (player == null || !player.isOnline()) {
         return;
      }
      StatsContainer container = this.containerOrCreate(uuid, player.getName());
      if (container == null || !container.isHydrated()) {
         return;
      }
      long newStarLevel = this.getStars(uuid);
      long lastStarLevel = container.getLastStarLevel();
      if (lastStarLevel == newStarLevel) {
         return;
      }

      // Store the new baseline first so repeated refreshes cannot replay it.
      container.setLastStarLevel(newStarLevel);
      if (shouldAnnounceStarUp(lastStarLevel, newStarLevel)) {
         // A player may have gained several levels while offline; announce only
         // the newly found level once instead of cycling through every level.
         service.playStarUpEffects(player, newStarLevel);
      }
   }

   static boolean shouldAnnounceStarUp(long lastStarLevel, long newStarLevel) {
      return lastStarLevel >= 0L && newStarLevel > lastStarLevel;
   }

   // ── Collections ───────────────────────────────────────────────────────────

   public long getCollectionAmount(UUID uuid, String collectionId) {
      if (uuid == null || collectionId == null) {
         return 0L;
      }
      StatsContainer container = this.container(uuid);
      return container == null ? 0L : container.getCollection(collectionId);
   }

   public void addCollectionAmount(Player player, String collectionId, long delta) {
      if (this.useVanillaCollections() || player == null || delta <= 0L || collectionId == null) {
         return;
      }
      CollectionsService service = CollectionsService.getInstance();
      if (service != null) {
         service.dbIncrement(player, collectionId, delta);
      }
   }

   public boolean setCollectionAmount(UUID uuid, String playerName, String collectionId, long amount) {
      if (this.useVanillaCollections() || uuid == null || collectionId == null) {
         return false;
      }
      CollectionsService service = CollectionsService.getInstance();
      return service != null && service.dbSetAmount(uuid, playerName, collectionId, amount);
   }

   public long getTotalCollected(UUID uuid) {
      if (uuid == null) {
         return 0L;
      }
      StatsContainer container = this.container(uuid);
      if (container != null) {
         return container.totalCollected();
      }
      CollectionsService service = CollectionsService.getInstance();
      if (service == null) {
         return 0L;
      }
      long total = 0L;
      for (String id : service.getConfig().getDefinitionsById().keySet()) {
         total += this.getCollectionAmount(uuid, id);
      }
      return total;
   }
}
