package gg.drak.opendonut.stats;

import gg.drak.opendonut.collections.CollectionsService;
import gg.drak.opendonut.progression.ProgressionPlayerData;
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
 * <p>When vanilla sync is enabled, values are read from Bukkit statistics and never saved.
 * Otherwise values are read/written through the database-backed services.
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

   // ── Progression counters ──────────────────────────────────────────────────

   public double getProgressionStat(UUID uuid, ProgressionStatType type) {
      if (uuid == null || type == null) {
         return 0.0D;
      }
      // Chat / joins / leaves have no vanilla totals — always read from OpenDonut storage.
      if (this.useVanillaProgression() && !type.isAlwaysTracked()) {
         return VanillaProgressionSync.read(uuid, type);
      }
      ProgressionService service = ProgressionService.getInstance();
      return service == null ? 0.0D : service.dbGetStat(uuid, type);
   }

   public Map<ProgressionStatType, Double> getAllProgressionStats(UUID uuid) {
      EnumMap<ProgressionStatType, Double> values = new EnumMap<>(ProgressionStatType.class);
      if (uuid == null) {
         return values;
      }
      if (this.useVanillaProgression()) {
         Player online = Bukkit.getPlayer(uuid);
         values.putAll(VanillaProgressionSync.compute(online != null ? online : Bukkit.getOfflinePlayer(uuid)));
         ProgressionService service = ProgressionService.getInstance();
         for (ProgressionStatType type : ProgressionStatType.values()) {
            if (type.isAlwaysTracked()) {
               values.put(type, service == null ? 0.0D : service.dbGetStat(uuid, type));
            }
         }
         return values;
      }
      for (ProgressionStatType type : ProgressionStatType.values()) {
         values.put(type, this.getProgressionStat(uuid, type));
      }
      return values;
   }

   public void addProgressionStat(UUID uuid, String name, ProgressionStatType type, double amount) {
      if (amount == 0.0D || type == null || uuid == null) {
         return;
      }
      // Vanilla mode skips live tracking for vanilla-backed stats; chat/joins/leaves still accumulate.
      if (this.useVanillaProgression() && !type.isAlwaysTracked()) {
         return;
      }
      ProgressionService service = ProgressionService.getInstance();
      if (service != null) {
         service.dbAddStat(uuid, name, type, amount);
      }
   }

   public void setProgressionStat(UUID uuid, String name, ProgressionStatType type, double value) {
      if (type == null || uuid == null) {
         return;
      }
      if (this.useVanillaProgression() && !type.isAlwaysTracked()) {
         return;
      }
      ProgressionService service = ProgressionService.getInstance();
      if (service != null) {
         service.dbSetStat(uuid, name, type, value);
      }
   }

   public void removeProgressionStat(UUID uuid, String name, ProgressionStatType type, double amount) {
      if (amount == 0.0D || type == null || uuid == null) {
         return;
      }
      if (this.useVanillaProgression() && !type.isAlwaysTracked()) {
         return;
      }
      ProgressionService service = ProgressionService.getInstance();
      if (service != null) {
         service.dbRemoveStat(uuid, name, type, amount);
      }
   }

   // ── Derived stars / XP ────────────────────────────────────────────────────

   public double getTotalWeightedXp(UUID uuid) {
      if (uuid == null) {
         return 0.0D;
      }
      double total = 0.0D;
      for (ProgressionStatType type : ProgressionStatType.values()) {
         total += this.getProgressionStat(uuid, type) * type.getWeight();
      }
      return total;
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

   /** Notify the online player if derived stars increased since last notification. */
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
      ProgressionPlayerData data = service.get(uuid);
      if (data == null) {
         data = service.load(uuid, player.getName());
      }
      long stars = this.getStars(uuid);
      long last = data.getLastNotifiedStars();
      if (last < 0L) {
         data.setLastNotifiedStars(stars);
         return;
      }
      if (stars > last) {
         for (long s = last + 1L; s <= stars; s++) {
            service.playStarUpEffects(player, s);
         }
         data.setLastNotifiedStars(stars);
      } else if (stars < last) {
         data.setLastNotifiedStars(stars);
      }
   }

   // ── Collections ───────────────────────────────────────────────────────────

   public long getCollectionAmount(UUID uuid, String collectionId) {
      if (uuid == null || collectionId == null) {
         return 0L;
      }
      if (this.useVanillaCollections()) {
         return VanillaCollectionsSync.read(uuid, collectionId);
      }
      CollectionsService service = CollectionsService.getInstance();
      return service == null ? 0L : service.dbGetAmount(uuid, collectionId);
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
      CollectionsService service = CollectionsService.getInstance();
      if (service == null) {
         return 0L;
      }
      if (this.useVanillaCollections()) {
         long total = 0L;
         for (String id : service.getConfig().getDefinitionsById().keySet()) {
            total += this.getCollectionAmount(uuid, id);
         }
         return total;
      }
      return service.dbGetTotalCollected(uuid);
   }
}
