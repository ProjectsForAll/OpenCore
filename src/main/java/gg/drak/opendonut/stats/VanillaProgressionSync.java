package gg.drak.opendonut.stats;

import gg.drak.opendonut.progression.ProgressionStatType;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;

/**
 * Reads Bukkit/vanilla statistics for progression counters (read-through only).
 */
public final class VanillaProgressionSync {
   private VanillaProgressionSync() {
   }

   public static Map<ProgressionStatType, Double> compute(OfflinePlayer player) {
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
      // CHAT_MESSAGES / JOINS have no faithful vanilla totals — stay 0 in vanilla mode.
      return values;
   }

   public static double read(UUID uuid, ProgressionStatType type) {
      if (uuid == null || type == null) {
         return 0.0D;
      }
      Player online = Bukkit.getPlayer(uuid);
      OfflinePlayer player = online != null ? online : Bukkit.getOfflinePlayer(uuid);
      return read(player, type);
   }

   public static double read(OfflinePlayer player, ProgressionStatType type) {
      if (player == null || type == null) {
         return 0.0D;
      }
      return switch (type) {
         case BROKEN_BLOCKS -> Math.max(0.0D, sumTyped(player, Statistic.MINE_BLOCK, true));
         case PLACED_BLOCKS -> Math.max(0.0D, sumTyped(player, Statistic.USE_ITEM, true));
         case KILLS -> Math.max(0.0D, untyped(player, Statistic.PLAYER_KILLS));
         case MOB_KILLS -> Math.max(0.0D, untyped(player, Statistic.MOB_KILLS));
         case FISH_CAUGHT -> Math.max(0.0D, untyped(player, Statistic.FISH_CAUGHT));
         case ITEMS_ENCHANTED -> Math.max(0.0D, untyped(player, Statistic.ITEM_ENCHANTED));
         case ITEMS_CRAFTED -> Math.max(0.0D, sumTyped(player, Statistic.CRAFT_ITEM, false));
         case CHAT_MESSAGES, JOINS -> 0.0D;
      };
   }

   public static SyncResult preview(Player player) {
      if (player == null) {
         return SyncResult.failed("Player is unavailable.");
      }
      Map<ProgressionStatType, Double> values = compute(player);
      return SyncResult.ok(values.size(), "Vanilla progression stats are read-through (not saved).");
   }

   private static void put(Map<ProgressionStatType, Double> values, ProgressionStatType type, double value) {
      if (value >= 0.0D) {
         values.put(type, value);
      }
   }

   private static double untyped(OfflinePlayer player, Statistic statistic) {
      try {
         return Math.max(0, player.getStatistic(statistic));
      } catch (IllegalArgumentException | IllegalStateException ignored) {
         return -1.0D;
      }
   }

   private static double sumTyped(OfflinePlayer player, Statistic statistic, boolean blocksOnly) {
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
         } catch (IllegalArgumentException | IllegalStateException ignored) {
         }
      }
      return total;
   }

   public record SyncResult(boolean success, String message, int fieldsUpdated) {
      static SyncResult ok(int fields, String message) {
         return new SyncResult(true, message, fields);
      }

      static SyncResult failed(String message) {
         return new SyncResult(false, message, 0);
      }
   }
}
