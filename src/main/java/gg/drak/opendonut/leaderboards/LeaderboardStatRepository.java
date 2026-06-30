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
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "CREATE TABLE IF NOT EXISTS donut_leaderboard_stats ("
               + "leaderboard_id VARCHAR(64) NOT NULL,"
               + "uuid VARCHAR(36) NOT NULL,"
               + "player_name VARCHAR(16),"
               + "value DOUBLE NOT NULL DEFAULT 0,"
               + "updated_at BIGINT NOT NULL DEFAULT 0,"
               + "PRIMARY KEY (leaderboard_id, uuid)"
               + ")"
         );
      ) {
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance()
            .getLogger()
            .severe("[LeaderboardRanks] Failed to create stats table: " + exception.getMessage());
      }

      this.createIndexIfNeeded();
   }

   private void createIndexIfNeeded() {
      try (Connection connection = o0KoOo0o0K.getConnection()) {
         if (o0KoOo0o0K.isMySql()) {
            try (
               PreparedStatement check = connection.prepareStatement(
                  "SELECT COUNT(*) FROM information_schema.statistics WHERE table_name = 'donut_leaderboard_stats' AND index_name = 'idx_lb_stats_value'"
               );
               ResultSet result = check.executeQuery()
            ) {
               if (result.next() && result.getInt(1) == 0) {
                  try (PreparedStatement create = connection.prepareStatement(
                     "CREATE INDEX idx_lb_stats_value ON donut_leaderboard_stats(leaderboard_id, value DESC)"
                  )) {
                     create.executeUpdate();
                  }
               }
            }
         } else {
            try (PreparedStatement create = connection.prepareStatement(
               "CREATE INDEX IF NOT EXISTS idx_lb_stats_value ON donut_leaderboard_stats(leaderboard_id, value DESC)"
            )) {
               create.executeUpdate();
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance()
            .getLogger()
            .warning("[LeaderboardRanks] Index migration warning: " + exception.getMessage());
      }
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

   private void upsertValues(Connection connection, String leaderboardId, Map<UUID, LeaderboardPlayerValue> values) throws SQLException {
      if (values.isEmpty()) {
         return;
      }

      long now = System.currentTimeMillis();
      String sql = buildUpsertSql();

      try (PreparedStatement statement = connection.prepareStatement(sql)) {
         int batchCount = 0;

         for (Map.Entry<UUID, LeaderboardPlayerValue> entry : values.entrySet()) {
            LeaderboardPlayerValue value = entry.getValue();
            statement.setString(1, leaderboardId);
            statement.setString(2, entry.getKey().toString());
            statement.setString(3, value.playerName());
            statement.setDouble(4, value.value());
            statement.setLong(5, now);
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

   private List<LeaderboardPlayerValue> getTopPlayers(Connection connection, String leaderboardId, int limit) throws SQLException {
      if (limit <= 0) {
         return List.of();
      }

      ArrayList<LeaderboardPlayerValue> top = new ArrayList<>(limit);

      try (
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid, player_name, value FROM donut_leaderboard_stats WHERE leaderboard_id = ? ORDER BY value DESC, player_name ASC LIMIT ?"
         )
      ) {
         statement.setString(1, leaderboardId);
         statement.setInt(2, limit);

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
         return "INSERT INTO donut_leaderboard_stats (leaderboard_id, uuid, player_name, value, updated_at) "
            + "VALUES (?, ?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE player_name = VALUES(player_name), value = VALUES(value), updated_at = VALUES(updated_at)";
      }

      return "INSERT INTO donut_leaderboard_stats (leaderboard_id, uuid, player_name, value, updated_at) "
         + "VALUES (?, ?, ?, ?, ?) "
         + "ON CONFLICT(leaderboard_id, uuid) DO UPDATE SET player_name = excluded.player_name, value = excluded.value, updated_at = excluded.updated_at";
   }

   public record LeaderboardPlayerValue(UUID uuid, String playerName, double value) {
   }
}
