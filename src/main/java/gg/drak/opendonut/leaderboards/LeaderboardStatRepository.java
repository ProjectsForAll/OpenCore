package gg.drak.opendonut.leaderboards;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.database.SchemaMigrations;
import gg.drak.opendonut.database.SeasonConfig;
import gg.drak.opendonut.leaderboards.LeaderboardRankConfig.LeaderboardDefinition;
import skido.o0KoOo0o0K;

/**
 * Persists polled leaderboard stat values in the shared plugin database.
 */
public final class LeaderboardStatRepository {
   private static final int UPSERT_BATCH_SIZE = 256;

   public LeaderboardStatRepository() {
      this.createTables();
   }

   private void createTables() {
      SchemaMigrations.ensureStatsSeasonSchema();
   }

   /**
    * Persists polled values and loads current top players using one pooled connection.
    */
   public Map<String, List<LeaderboardPlayerValue>> persistPolledValuesAndLoadTops(
      Map<String, Map<UUID, LeaderboardPlayerValue>> polledValues,
      Map<String, LeaderboardDefinition> leaderboards
   ) throws SQLException {
      Map<String, List<LeaderboardPlayerValue>> topsByLeaderboard = new HashMap<>();

      for (Map.Entry<String, Map<UUID, LeaderboardPlayerValue>> entry : polledValues.entrySet()) {
         LeaderboardDefinition leaderboard = leaderboards.get(entry.getKey());
         if (leaderboard == null) {
            continue;
         }

         try (Connection connection = o0KoOo0o0K.getConnection()) {
            this.upsertValues(connection, entry.getKey(), entry.getValue());
            topsByLeaderboard.put(
               leaderboard.id(),
               this.getTopPlayers(connection, leaderboard.id(), leaderboard.maxRankPosition())
            );
         }
      }

      return topsByLeaderboard;
   }

   private void upsertValues(Connection connection, String leaderboardId, Map<UUID, LeaderboardPlayerValue> values)
      throws SQLException {
      if (values.isEmpty()) {
         return;
      }

      long now = System.currentTimeMillis();
      int seasonId = SeasonConfig.current();
      String sql = buildUpsertSql();

      try (PreparedStatement statement = connection.prepareStatement(sql)) {
         int batchCount = 0;

         for (Map.Entry<UUID, LeaderboardPlayerValue> entry : values.entrySet()) {
            LeaderboardPlayerValue value = entry.getValue();
            statement.setInt(1, seasonId);
            statement.setString(2, leaderboardId);
            statement.setString(3, entry.getKey().toString());
            statement.setString(4, value.playerName());
            statement.setDouble(5, value.value());
            statement.setLong(6, now);
            statement.addBatch();
            batchCount++;

            if (batchCount % UPSERT_BATCH_SIZE == 0) {
               statement.executeBatch();
               statement.clearBatch();
            }
         }

         if (batchCount % UPSERT_BATCH_SIZE != 0) {
            statement.executeBatch();
         }
      }
   }

   private List<LeaderboardPlayerValue> getTopPlayers(Connection connection, String leaderboardId, int limit)
      throws SQLException {
      if (limit <= 0) {
         return List.of();
      }

      int seasonId = SeasonConfig.current();
      ArrayList<LeaderboardPlayerValue> top = new ArrayList<>(limit);

      try (
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid, player_name, value FROM donut_leaderboard_stats "
               + "WHERE season_id = ? AND leaderboard_id = ? ORDER BY value DESC, player_name ASC LIMIT ?"
         )
      ) {
         statement.setInt(1, seasonId);
         statement.setString(2, leaderboardId);
         statement.setInt(3, limit);

         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               top.add(
                  new LeaderboardPlayerValue(
                     UUID.fromString(result.getString("uuid")),
                     result.getString("player_name"),
                     result.getDouble("value")
                  )
               );
            }
         }
      }

      return top;
   }

   private static String buildUpsertSql() {
      if (o0KoOo0o0K.isMySql()) {
         return "INSERT INTO donut_leaderboard_stats (season_id, leaderboard_id, uuid, player_name, value, updated_at) "
            + "VALUES (?, ?, ?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE player_name = VALUES(player_name), value = VALUES(value), updated_at = VALUES(updated_at)";
      }

      return "INSERT INTO donut_leaderboard_stats (season_id, leaderboard_id, uuid, player_name, value, updated_at) "
         + "VALUES (?, ?, ?, ?, ?, ?) "
         + "ON CONFLICT(season_id, leaderboard_id, uuid) DO UPDATE SET player_name = excluded.player_name, "
         + "value = excluded.value, updated_at = excluded.updated_at";
   }

   public record LeaderboardPlayerValue(UUID uuid, String playerName, double value) {
   }
}
