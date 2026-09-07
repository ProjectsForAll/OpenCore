package gg.drak.opendonut.stats;

import gg.drak.opendonut.collections.CollectionsListener;
import gg.drak.opendonut.collections.CollectionsService;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;

/**
 * Reads Bukkit/vanilla statistics for collection amounts.
 * Preview helpers are read-through; {@link #applyToDatabase(Player)} persists into OpenDonut.
 */
public final class VanillaCollectionsSync {
   private VanillaCollectionsSync() {
   }

   public static Map<String, Long> compute(OfflinePlayer player) {
      HashMap<String, Long> totals = new HashMap<>();
      if (player == null) {
         return totals;
      }
      accumulate(totals, CollectionsListener.blockCollections(), player, Statistic.MINE_BLOCK);
      accumulate(totals, CollectionsListener.dropCollections(), player, Statistic.PICKUP);
      accumulate(totals, CollectionsListener.fishCollections(), player, Statistic.PICKUP);
      // Best-effort: vanilla has no fill-specific stat split by liquid; USE_ITEM counts placing those buckets.
      accumulate(totals, CollectionsListener.bucketCollections(), player, Statistic.USE_ITEM);
      return totals;
   }

   public static long read(UUID uuid, String collectionId) {
      if (uuid == null || collectionId == null) {
         return 0L;
      }
      Player online = Bukkit.getPlayer(uuid);
      OfflinePlayer player = online != null ? online : Bukkit.getOfflinePlayer(uuid);
      return compute(player).getOrDefault(collectionId, 0L);
   }

   public static SyncResult preview(Player player) {
      if (player == null) {
         return SyncResult.failed("Player is unavailable.");
      }
      Map<String, Long> totals = compute(player);
      return SyncResult.ok(totals.size(), "Vanilla collection stats are read-through (not saved).");
   }

   /** Writes vanilla-derived collection amounts into the collections DB and cache. */
   public static SyncResult applyToDatabase(OfflinePlayer player) {
      if (player == null || player.getUniqueId() == null) {
         return SyncResult.failed("Player is unavailable.");
      }
      CollectionsService service = CollectionsService.getInstance();
      if (service == null) {
         return SyncResult.failed("Collections are currently disabled.");
      }

      UUID uuid = player.getUniqueId();
      String name = player.getName() != null && !player.getName().isBlank()
         ? player.getName()
         : uuid.toString();

      Map<String, Long> totals = compute(player);
      StatsRegistry registry = StatsRegistry.get();
      StatsContainer container = registry == null ? null : registry.getOrCreate(uuid, name);
      int updated = 0;
      if (container != null) {
         container.setName(name);
         container.applyCollections(totals);
         updated = totals.size();
         if (registry != null) {
            container.markDirty();
            registry.saveOne(uuid, false, true);
         }
      } else {
         for (Map.Entry<String, Long> entry : totals.entrySet()) {
            if (service.dbSetAmount(uuid, name, entry.getKey(), entry.getValue())) {
               updated++;
            }
         }
      }
      return SyncResult.ok(updated, "Saved " + updated + " collection amounts.");
   }

   private static void accumulate(
      Map<String, Long> totals, Map<Material, String> mapping, OfflinePlayer player, Statistic statistic
   ) {
      if (mapping == null || mapping.isEmpty()) {
         return;
      }
      for (Map.Entry<Material, String> entry : mapping.entrySet()) {
         try {
            long value = Math.max(0, player.getStatistic(statistic, entry.getKey()));
            if (value > 0L) {
               totals.merge(entry.getValue(), value, Long::sum);
            }
         } catch (IllegalArgumentException | IllegalStateException ignored) {
         }
      }
   }

   public record SyncResult(boolean success, String message, int collectionsUpdated) {
      static SyncResult ok(int updated, String message) {
         return new SyncResult(true, message, updated);
      }

      static SyncResult failed(String message) {
         return new SyncResult(false, message, 0);
      }
   }
}
