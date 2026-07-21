package gg.drak.opendonut.stats;

import gg.drak.opendonut.collections.CollectionsListener;
import gg.drak.opendonut.collections.CollectionsService;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;

/**
 * Copies Bukkit/vanilla statistics into collection amounts.
 */
public final class VanillaCollectionsSync {
   private VanillaCollectionsSync() {
   }

   public static Map<String, Long> compute(Player player) {
      HashMap<String, Long> totals = new HashMap<>();
      if (player == null) {
         return totals;
      }
      accumulate(totals, CollectionsListener.blockCollections(), player, Statistic.MINE_BLOCK);
      accumulate(totals, CollectionsListener.dropCollections(), player, Statistic.PICKUP);
      accumulate(totals, CollectionsListener.fishCollections(), player, Statistic.PICKUP);
      return totals;
   }

   public static SyncResult apply(Player player, Map<String, Long> totals) {
      CollectionsService service = CollectionsService.getInstance();
      if (service == null || player == null || totals == null) {
         return SyncResult.failed("Collections are unavailable.");
      }

      int updated = 0;
      for (Map.Entry<String, Long> entry : totals.entrySet()) {
         if (service.getConfig().getDefinition(entry.getKey()) == null) {
            continue;
         }
         if (service.setAmount(player.getUniqueId(), player.getName(), entry.getKey(), entry.getValue())) {
            updated++;
         }
      }
      return SyncResult.ok(updated);
   }

   public static SyncResult sync(Player player) {
      return apply(player, compute(player));
   }

   private static void accumulate(
      Map<String, Long> totals, Map<Material, String> mapping, Player player, Statistic statistic
   ) {
      for (Map.Entry<Material, String> entry : mapping.entrySet()) {
         try {
            long value = Math.max(0, player.getStatistic(statistic, entry.getKey()));
            if (value > 0L) {
               totals.merge(entry.getValue(), value, Long::sum);
            }
         } catch (IllegalArgumentException ignored) {
         }
      }
   }

   public record SyncResult(boolean success, String message, int collectionsUpdated) {
      static SyncResult ok(int updated) {
         return new SyncResult(true, "Synced " + updated + " collections from vanilla stats.", updated);
      }

      static SyncResult failed(String message) {
         return new SyncResult(false, message, 0);
      }
   }
}
