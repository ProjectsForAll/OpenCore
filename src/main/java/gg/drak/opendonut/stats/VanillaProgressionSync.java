package gg.drak.opendonut.stats;

import gg.drak.opendonut.progression.ProgressionService;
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
 * Reads Bukkit/vanilla statistics for progression counters.
 * Preview helpers are read-through; {@link #applyToDatabase(Player)} persists into OpenDonut.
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
      put(values, ProgressionStatType.ELYTRA_FLIGHT, cmToBlocks(untyped(player, Statistic.AVIATE_ONE_CM)));
      put(values, ProgressionStatType.WALKING, cmToBlocks(
         Math.max(0.0D, untyped(player, Statistic.WALK_ONE_CM))
            + Math.max(0.0D, untyped(player, Statistic.SPRINT_ONE_CM))
      ));
      put(values, ProgressionStatType.SWIMMING, cmToBlocks(untyped(player, Statistic.SWIM_ONE_CM)));
      put(values, ProgressionStatType.ITEMS_PICKED_UP, sumTyped(player, Statistic.PICKUP, false));
      put(values, ProgressionStatType.ITEMS_DROPPED, sumTyped(player, Statistic.DROP, false));
      // CHAT_MESSAGES / JOINS / LEAVES have no faithful vanilla totals — middleware reads those from DB.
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
         case ELYTRA_FLIGHT -> Math.max(0.0D, cmToBlocks(untyped(player, Statistic.AVIATE_ONE_CM)));
         case WALKING -> Math.max(0.0D, cmToBlocks(
            Math.max(0.0D, untyped(player, Statistic.WALK_ONE_CM))
               + Math.max(0.0D, untyped(player, Statistic.SPRINT_ONE_CM))
         ));
         case SWIMMING -> Math.max(0.0D, cmToBlocks(untyped(player, Statistic.SWIM_ONE_CM)));
         case ITEMS_PICKED_UP -> Math.max(0.0D, sumTyped(player, Statistic.PICKUP, false));
         case ITEMS_DROPPED -> Math.max(0.0D, sumTyped(player, Statistic.DROP, false));
         case CHAT_MESSAGES, JOINS, LEAVES -> 0.0D;
      };
   }

   private static double cmToBlocks(double cm) {
      if (cm <= 0.0D) {
         return 0.0D;
      }
      return cm / 100.0D;
   }

   public static SyncResult preview(Player player) {
      if (player == null) {
         return SyncResult.failed("Player is unavailable.");
      }
      Map<ProgressionStatType, Double> values = compute(player);
      return SyncResult.ok(values.size(), "Vanilla progression stats are read-through (not saved).");
   }

   /**
    * Writes vanilla-derived counters into the progression DB (and in-memory cache), then forces a save.
    * Does not overwrite CHAT_MESSAGES / JOINS / LEAVES (no faithful vanilla totals).
    */
   public static SyncResult applyToDatabase(OfflinePlayer player) {
      if (player == null || player.getUniqueId() == null) {
         return SyncResult.failed("Player is unavailable.");
      }
      ProgressionService service = ProgressionService.getInstance();
      if (service == null) {
         return SyncResult.failed("Progression is currently disabled.");
      }

      UUID uuid = player.getUniqueId();
      String name = player.getName() != null && !player.getName().isBlank()
         ? player.getName()
         : uuid.toString();

      Map<ProgressionStatType, Double> values = compute(player);
      StatsRegistry registry = StatsRegistry.get();
      StatsContainer container = registry == null ? null : registry.getOrCreate(uuid, name);
      int updated = 0;
      if (container != null) {
         container.setName(name);
         container.applyProgression(values, true);
         updated = values.size();
      } else {
         for (Map.Entry<ProgressionStatType, Double> entry : values.entrySet()) {
            service.dbSetStat(uuid, name, entry.getKey(), entry.getValue());
            updated++;
         }
      }
      service.forcePersist(uuid);
      long stars = PlayerStatsMiddleware.get().getStars(uuid);
      return SyncResult.ok(
         updated,
         "Saved " + updated + " progression counters (stars now " + stars + ")."
      );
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
