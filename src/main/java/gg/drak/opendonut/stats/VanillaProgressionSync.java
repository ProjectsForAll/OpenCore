package gg.drak.opendonut.stats;

import gg.drak.opendonut.progression.ProgressionService;
import gg.drak.opendonut.progression.ProgressionStatType;
import java.util.EnumMap;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;

/**
 * Copies Bukkit/vanilla statistics into progression counters.
 */
public final class VanillaProgressionSync {
   private VanillaProgressionSync() {
   }

   public static Map<ProgressionStatType, Double> compute(Player player) {
      EnumMap<ProgressionStatType, Double> values = new EnumMap<>(ProgressionStatType.class);
      if (player == null) {
         return values;
      }
      put(values, ProgressionStatType.BROKEN_BLOCKS, sumTyped(player, Statistic.MINE_BLOCK, true));
      put(values, ProgressionStatType.PLACED_BLOCKS, sumTyped(player, Statistic.USE_ITEM, true));
      put(values, ProgressionStatType.KILLS, untyped(player, Statistic.PLAYER_KILLS));
      put(values, ProgressionStatType.MOB_KILLS, untyped(player, Statistic.MOB_KILLS));
      put(values, ProgressionStatType.FISH_CAUGHT, untyped(player, Statistic.FISH_CAUGHT));
      put(values, ProgressionStatType.ITEMS_ENCHANTED, untyped(player, Statistic.ITEM_ENCHANTED));
      put(values, ProgressionStatType.ITEMS_CRAFTED, sumTyped(player, Statistic.CRAFT_ITEM, false));
      return values;
   }

   public static SyncResult apply(Player player, Map<ProgressionStatType, Double> values) {
      ProgressionService service = ProgressionService.getInstance();
      if (service == null || player == null || values == null) {
         return SyncResult.failed("Progression is unavailable.");
      }

      int updated = 0;
      for (Map.Entry<ProgressionStatType, Double> entry : values.entrySet()) {
         if (entry.getValue() == null || entry.getValue() < 0.0D) {
            continue;
         }
         service.setStat(player.getUniqueId(), player.getName(), entry.getKey(), entry.getValue());
         updated++;
      }
      service.checkLevelUp(service.load(player.getUniqueId(), player.getName()));
      return SyncResult.ok(updated);
   }

   public static SyncResult sync(Player player) {
      return apply(player, compute(player));
   }

   private static void put(Map<ProgressionStatType, Double> values, ProgressionStatType type, double value) {
      if (value >= 0.0D) {
         values.put(type, value);
      }
   }

   private static double untyped(Player player, Statistic statistic) {
      try {
         return Math.max(0, player.getStatistic(statistic));
      } catch (IllegalArgumentException ignored) {
         return -1.0D;
      }
   }

   private static double sumTyped(Player player, Statistic statistic, boolean blocksOnly) {
      long total = 0L;
      for (Material material : Material.values()) {
         if (material.isAir()) {
            continue;
         }
         if (blocksOnly && !material.isBlock()) {
            continue;
         }
         if (!blocksOnly && !material.isItem()) {
            continue;
         }
         try {
            total += Math.max(0, player.getStatistic(statistic, material));
         } catch (IllegalArgumentException ignored) {
         }
      }
      return total;
   }

   public record SyncResult(boolean success, String message, int fieldsUpdated) {
      static SyncResult ok(int fields) {
         return new SyncResult(true, "Synced " + fields + " progression fields from vanilla stats.", fields);
      }

      static SyncResult failed(String message) {
         return new SyncResult(false, message, 0);
      }
   }
}
