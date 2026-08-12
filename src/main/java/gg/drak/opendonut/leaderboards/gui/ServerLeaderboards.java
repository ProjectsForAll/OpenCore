package gg.drak.opendonut.leaderboards.gui;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.database.SeasonConfig;
import gg.drak.opendonut.economy.DonutEconomy;
import gg.drak.opendonut.playtime.PlaytimeFormat;
import gg.drak.opendonut.playtime.PlaytimeLeaderboards;
import gg.drak.opendonut.progression.ProgressionService;
import gg.drak.opendonut.progression.ProgressionStatType;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import skido.o0KoOo0o0K;

/**
 * Data loaders for {@code /leaderboards}. Avoids the legacy obfuscated stats cache that often
 * never becomes ready (permanent blank / loading clock GUIs).
 */
public final class ServerLeaderboards {
   private static final NumberFormat MONEY = NumberFormat.getNumberInstance(Locale.US);
   private static final int LIMIT = LeaderboardCache.LIMIT;

   static {
      MONEY.setMaximumFractionDigits(2);
      MONEY.setMinimumFractionDigits(0);
   }

   private ServerLeaderboards() {
   }

   public static void open(Player viewer, ServerLeaderboardType type, Runnable backAction) {
      if (viewer == null || type == null) {
         return;
      }
      LeaderboardOpen.openAsync(
         viewer,
         type.titleRaw(),
         type.scoreNoun(),
         type.cacheKey(),
         () -> load(type),
         backAction
      );
   }

   public static List<LeaderboardEntry> load(ServerLeaderboardType type) {
      if (type == null) {
         return List.of();
      }
      return switch (type) {
         case MONEY -> loadMoney();
         case PLAYTIME -> PlaytimeLeaderboards.loadTop();
         case DEATHS -> loadStatistic(Statistic.DEATHS, false);
         case MOB_KILLS -> loadProgressionOrStatistic(ProgressionStatType.MOB_KILLS, Statistic.MOB_KILLS);
         case BLOCKS_BROKEN -> loadProgressionOrPlayerStats(
            ProgressionStatType.BROKEN_BLOCKS, "blocks_broken"
         );
         case BLOCKS_PLACED -> loadProgressionOrPlayerStats(
            ProgressionStatType.PLACED_BLOCKS, "blocks_placed"
         );
      };
   }

   private static List<LeaderboardEntry> loadMoney() {
      DonutEconomy donut = resolveDonutEconomy();
      if (donut != null) {
         if (!donut.isLeaderboardReady() || donut.getLeaderboardCache().isEmpty()) {
            donut.forceLeaderboardRefresh();
            // Force path is async; fall through to a direct SQL read so opens aren't blank.
         } else {
            return fromEconomyCache(donut.getLeaderboardCache());
         }
      }

      ArrayList<LeaderboardEntry> fromSql = loadMoneyFromSql();
      if (!fromSql.isEmpty()) {
         return fromSql;
      }
      if (donut != null) {
         return fromEconomyCache(donut.getLeaderboardCache());
      }
      return List.of();
   }

   private static List<LeaderboardEntry> fromEconomyCache(List<DonutEconomy.LeaderboardEntry> cache) {
      if (cache == null || cache.isEmpty()) {
         return List.of();
      }
      int limit = Math.min(LIMIT, cache.size());
      ArrayList<LeaderboardEntry> entries = new ArrayList<>(limit);
      for (int i = 0; i < limit; i++) {
         DonutEconomy.LeaderboardEntry row = cache.get(i);
         entries.add(new LeaderboardEntry(
            i + 1,
            row.uuid,
            row.playerName,
            row.balance,
            "$" + MONEY.format(row.balance)
         ));
      }
      return entries;
   }

   private static ArrayList<LeaderboardEntry> loadMoneyFromSql() {
      ArrayList<LeaderboardEntry> entries = new ArrayList<>();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid, player_name, balance FROM donut_economy WHERE balance > 0 ORDER BY balance DESC LIMIT ?"
         )
      ) {
         statement.setInt(1, LIMIT);
         try (ResultSet result = statement.executeQuery()) {
            int rank = 1;
            while (result.next()) {
               UUID uuid = UUID.fromString(result.getString("uuid"));
               String name = result.getString("player_name");
               double balance = result.getDouble("balance");
               entries.add(new LeaderboardEntry(
                  rank++,
                  uuid,
                  name,
                  balance,
                  "$" + MONEY.format(balance)
               ));
            }
         }
      } catch (Exception exception) {
         DonutSMPCore plugin = DonutSMPCore.getInstance();
         if (plugin != null) {
            plugin.getLogger().warning("[Leaderboards] Money board SQL failed: " + exception.getMessage());
         }
      }
      return entries;
   }

   private static DonutEconomy resolveDonutEconomy() {
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      if (plugin == null) {
         return null;
      }
      Economy economy = plugin.getEconomy();
      return economy instanceof DonutEconomy donut ? donut : null;
   }

   private static List<LeaderboardEntry> loadProgressionOrStatistic(
      ProgressionStatType progressionType,
      Statistic statistic
   ) {
      ProgressionService progression = ProgressionService.getInstance();
      if (progression != null) {
         List<LeaderboardEntry> fromProgression = progression.getStatLeaderboard(progressionType, LIMIT);
         if (fromProgression != null && !fromProgression.isEmpty()) {
            return fromProgression;
         }
      }
      return loadStatistic(statistic, false);
   }

   private static List<LeaderboardEntry> loadProgressionOrPlayerStats(
      ProgressionStatType progressionType,
      String playerStatsColumn
   ) {
      ProgressionService progression = ProgressionService.getInstance();
      if (progression != null) {
         List<LeaderboardEntry> fromProgression = progression.getStatLeaderboard(progressionType, LIMIT);
         if (fromProgression != null && !fromProgression.isEmpty()) {
            return fromProgression;
         }
      }
      List<LeaderboardEntry> fromSql = loadPlayerStatsColumn(playerStatsColumn);
      if (!fromSql.isEmpty()) {
         return fromSql;
      }
      // Last resort: slow aggregate is skipped; empty is better than hanging forever.
      return List.of();
   }

   private static List<LeaderboardEntry> loadPlayerStatsColumn(String column) {
      if (!isSafeColumn(column)) {
         return List.of();
      }
      ArrayList<Scored> scored = new ArrayList<>();
      String sql = "SELECT uuid, " + column + " AS value FROM player_stats "
         + "WHERE season_id = ? AND " + column + " > 0 ORDER BY " + column + " DESC LIMIT ?";
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setInt(1, SeasonConfig.current());
         statement.setInt(2, LIMIT);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               UUID uuid = UUID.fromString(result.getString("uuid"));
               long value = result.getLong("value");
               String name = nameOf(uuid);
               scored.add(new Scored(uuid, name, value));
            }
         }
      } catch (Exception exception) {
         DonutSMPCore plugin = DonutSMPCore.getInstance();
         if (plugin != null) {
            plugin.getLogger().warning("[Leaderboards] player_stats board failed: " + exception.getMessage());
         }
         return List.of();
      }
      return toEntries(scored, false);
   }

   private static boolean isSafeColumn(String column) {
      return "blocks_broken".equals(column)
         || "blocks_placed".equals(column)
         || "deaths".equals(column)
         || "mob_kills".equals(column)
         || "playtime_ticks".equals(column)
         || "player_kills".equals(column);
   }

   private static List<LeaderboardEntry> loadStatistic(Statistic statistic, boolean playtimeFormat) {
      ArrayList<Scored> scored = new ArrayList<>();
      for (OfflinePlayer offline : Bukkit.getOfflinePlayers()) {
         if (offline == null || offline.getUniqueId() == null) {
            continue;
         }
         if (!offline.hasPlayedBefore() && !offline.isOnline()) {
            continue;
         }
         long value;
         try {
            value = Math.max(0, offline.getStatistic(statistic));
         } catch (IllegalArgumentException | IllegalStateException ignored) {
            continue;
         }
         if (value <= 0L) {
            continue;
         }
         String name = offline.getName();
         if (name == null || name.isBlank()) {
            name = "Unknown";
         }
         scored.add(new Scored(offline.getUniqueId(), name, value));
      }
      scored.sort(Comparator.comparingLong(Scored::value).reversed());
      if (scored.size() > LIMIT) {
         scored = new ArrayList<>(scored.subList(0, LIMIT));
      }
      return toEntries(scored, playtimeFormat);
   }

   private static List<LeaderboardEntry> toEntries(List<Scored> scored, boolean playtimeFormat) {
      ArrayList<LeaderboardEntry> entries = new ArrayList<>(scored.size());
      for (int i = 0; i < scored.size(); i++) {
         Scored row = scored.get(i);
         String label = playtimeFormat
            ? PlaytimeFormat.format(row.value())
            : LeaderboardEntry.of(0, row.uuid(), row.name(), row.value()).scoreLabel();
         entries.add(new LeaderboardEntry(i + 1, row.uuid(), row.name(), row.value(), label));
      }
      return entries;
   }

   private static String nameOf(UUID uuid) {
      OfflinePlayer offline = Bukkit.getOfflinePlayer(uuid);
      String name = offline.getName();
      return name == null || name.isBlank() ? "Unknown" : name;
   }

   private record Scored(UUID uuid, String name, long value) {
   }
}
