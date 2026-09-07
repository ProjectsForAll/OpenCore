package gg.drak.opendonut.community;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.database.SchemaMigrations;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Logger;
import skido.o0KoOo0o0K;

public final class CommunityGoalsRepository {
   public CommunityGoalsRepository() {
      this.createTables();
   }

   private void createTables() {
      try (Connection connection = o0KoOo0o0K.getConnection(); Statement statement = connection.createStatement()) {
         statement.executeUpdate(
            "CREATE TABLE IF NOT EXISTS donut_community_goals ("
               + "id VARCHAR(64) PRIMARY KEY,"
               + "goal_type VARCHAR(16) NOT NULL,"
               + "status VARCHAR(16) NOT NULL,"
               + "created_at BIGINT NOT NULL,"
               + "started_at BIGINT NOT NULL DEFAULT 0,"
               + "ended_at BIGINT NOT NULL DEFAULT 0,"
               + "timed_end_at BIGINT NOT NULL DEFAULT 0"
               + ")"
         );
         if (!SchemaMigrations.columnExists(
            connection, o0KoOo0o0K.isMySql(), "donut_community_goals", "timed_end_at"
         )) {
            statement.executeUpdate(
               "ALTER TABLE donut_community_goals ADD COLUMN timed_end_at BIGINT NOT NULL DEFAULT 0"
            );
         }
         statement.executeUpdate(
            "CREATE TABLE IF NOT EXISTS donut_community_goal_rules ("
               + "goal_id VARCHAR(64) NOT NULL,"
               + "target_key VARCHAR(64) NOT NULL,"
               + "points BIGINT NOT NULL,"
               + "PRIMARY KEY (goal_id, target_key)"
               + ")"
         );
         if (o0KoOo0o0K.isMySql()) {
            statement.executeUpdate(
               "ALTER TABLE donut_community_goal_rules MODIFY COLUMN target_key VARCHAR(64) NOT NULL"
            );
         }
         statement.executeUpdate(
            "CREATE TABLE IF NOT EXISTS donut_community_goal_scores ("
               + "goal_id VARCHAR(64) NOT NULL,"
               + "uuid VARCHAR(36) NOT NULL,"
               + "player_name VARCHAR(16) NOT NULL,"
               + "points BIGINT NOT NULL DEFAULT 0,"
               + "PRIMARY KEY (goal_id, uuid)"
               + ")"
         );
         statement.executeUpdate(
            "CREATE TABLE IF NOT EXISTS donut_community_goal_mining_balances ("
               + "goal_id VARCHAR(64) NOT NULL,"
               + "uuid VARCHAR(36) NOT NULL,"
               + "target_key VARCHAR(64) NOT NULL,"
               + "balance BIGINT NOT NULL DEFAULT 0,"
               + "PRIMARY KEY (goal_id, uuid, target_key)"
               + ")"
         );
      } catch (SQLException exception) {
         this.logger().severe("[CommunityGoals] Failed to create tables: " + exception.getMessage());
      }
   }

   public List<CommunityGoal.GoalSnapshot> loadGoals() {
      List<CommunityGoal.GoalSnapshot> goals = new ArrayList<>();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT id, goal_type, status, created_at, started_at, ended_at, timed_end_at FROM donut_community_goals"
         );
         ResultSet result = statement.executeQuery()
      ) {
         while (result.next()) {
            try {
               goals.add(new CommunityGoal.GoalSnapshot(
                  result.getString("id"),
                  CommunityGoalType.valueOf(result.getString("goal_type")),
                  CommunityGoalStatus.valueOf(result.getString("status")),
                  result.getLong("created_at"),
                  result.getLong("started_at"),
                  result.getLong("ended_at"),
                  result.getLong("timed_end_at")
               ));
            } catch (IllegalArgumentException ignored) {
            }
         }
      } catch (SQLException exception) {
         this.logger().warning("[CommunityGoals] Failed to load goals: " + exception.getMessage());
      }
      return goals;
   }

   public Map<String, Long> loadRules(String goalId) {
      Map<String, Long> rules = new LinkedHashMap<>();
      if (goalId == null) {
         return rules;
      }
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT target_key, points FROM donut_community_goal_rules WHERE goal_id = ?"
         )
      ) {
         statement.setString(1, goalId);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               rules.put(result.getString("target_key"), Math.max(0L, result.getLong("points")));
            }
         }
      } catch (SQLException exception) {
         this.logger().warning("[CommunityGoals] Failed to load rules for " + goalId + ": " + exception.getMessage());
      }
      return rules;
   }

   public List<StoredScore> loadScores(String goalId) {
      List<StoredScore> scores = new ArrayList<>();
      if (goalId == null) {
         return scores;
      }
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid, player_name, points FROM donut_community_goal_scores WHERE goal_id = ?"
         )
      ) {
         statement.setString(1, goalId);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               try {
                  scores.add(new StoredScore(
                     UUID.fromString(result.getString("uuid")),
                     result.getString("player_name"),
                     Math.max(0L, result.getLong("points"))
                  ));
               } catch (IllegalArgumentException ignored) {
               }
            }
         }
      } catch (SQLException exception) {
         this.logger().warning("[CommunityGoals] Failed to load scores for " + goalId + ": " + exception.getMessage());
      }
      return scores;
   }

   public List<StoredMiningBalance> loadMiningBalances(String goalId) {
      List<StoredMiningBalance> balances = new ArrayList<>();
      if (goalId == null) {
         return balances;
      }
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid, target_key, balance FROM donut_community_goal_mining_balances WHERE goal_id = ?"
         )
      ) {
         statement.setString(1, goalId);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               try {
                  balances.add(new StoredMiningBalance(
                     UUID.fromString(result.getString("uuid")),
                     result.getString("target_key"),
                     result.getLong("balance")
                  ));
               } catch (IllegalArgumentException ignored) {
               }
            }
         }
      } catch (SQLException exception) {
         this.logger().warning("[CommunityGoals] Failed to load mining balances for " + goalId + ": " + exception.getMessage());
      }
      return balances;
   }

   public boolean saveGoal(CommunityGoal.GoalSnapshot goal) {
      if (goal == null) {
         return false;
      }
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_community_goals (id, goal_type, status, created_at, started_at, ended_at, timed_end_at) VALUES (?, ?, ?, ?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE goal_type = VALUES(goal_type), status = VALUES(status), created_at = VALUES(created_at), "
            + "started_at = VALUES(started_at), ended_at = VALUES(ended_at), timed_end_at = VALUES(timed_end_at)"
         : "INSERT INTO donut_community_goals (id, goal_type, status, created_at, started_at, ended_at, timed_end_at) VALUES (?, ?, ?, ?, ?, ?, ?) "
            + "ON CONFLICT(id) DO UPDATE SET goal_type = excluded.goal_type, status = excluded.status, "
            + "created_at = excluded.created_at, started_at = excluded.started_at, ended_at = excluded.ended_at, "
            + "timed_end_at = excluded.timed_end_at";
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, goal.id());
         statement.setString(2, goal.type().name());
         statement.setString(3, goal.status().name());
         statement.setLong(4, goal.createdAt());
         statement.setLong(5, goal.startedAt());
         statement.setLong(6, goal.endedAt());
         statement.setLong(7, goal.timedEndAt());
         statement.executeUpdate();
         return true;
      } catch (SQLException exception) {
         this.logger().warning("[CommunityGoals] Failed to save goal " + goal.id() + ": " + exception.getMessage());
         return false;
      }
   }

   public boolean saveRule(String goalId, String targetKey, long points) {
      if (goalId == null || targetKey == null || points <= 0L) {
         return false;
      }
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_community_goal_rules (goal_id, target_key, points) VALUES (?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE points = VALUES(points)"
         : "INSERT INTO donut_community_goal_rules (goal_id, target_key, points) VALUES (?, ?, ?) "
            + "ON CONFLICT(goal_id, target_key) DO UPDATE SET points = excluded.points";
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, goalId);
         statement.setString(2, targetKey);
         statement.setLong(3, points);
         statement.executeUpdate();
         return true;
      } catch (SQLException exception) {
         this.logger().warning("[CommunityGoals] Failed to save rule for " + goalId + ": " + exception.getMessage());
         return false;
      }
   }

   public boolean saveScoreDeltas(String goalId, Map<UUID, CommunityGoal.ScoreDelta> deltas) {
      if (goalId == null || deltas == null || deltas.isEmpty()) {
         return true;
      }
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_community_goal_scores (goal_id, uuid, player_name, points) VALUES (?, ?, ?, GREATEST(?, 0)) "
            + "ON DUPLICATE KEY UPDATE player_name = VALUES(player_name), points = GREATEST(points + VALUES(points), 0)"
         : "INSERT INTO donut_community_goal_scores (goal_id, uuid, player_name, points) VALUES (?, ?, ?, MAX(?, 0)) "
            + "ON CONFLICT(goal_id, uuid) DO UPDATE SET player_name = excluded.player_name, points = MAX(points + excluded.points, 0)";
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         for (Map.Entry<UUID, CommunityGoal.ScoreDelta> entry : deltas.entrySet()) {
            CommunityGoal.ScoreDelta delta = entry.getValue();
            if (entry.getKey() == null || delta == null || delta.points() == 0L) {
               continue;
            }
            statement.setString(1, goalId);
            statement.setString(2, entry.getKey().toString());
            statement.setString(3, delta.playerName());
            statement.setLong(4, delta.points());
            statement.addBatch();
         }
         statement.executeBatch();
         return true;
      } catch (SQLException exception) {
         this.logger().warning("[CommunityGoals] Failed to save scores for " + goalId + ": " + exception.getMessage());
         return false;
      }
   }

   public boolean saveMiningBalances(String goalId, Map<CommunityGoal.MiningBalanceKey, Long> balances) {
      if (goalId == null || balances == null || balances.isEmpty()) {
         return true;
      }
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_community_goal_mining_balances (goal_id, uuid, target_key, balance) VALUES (?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE balance = VALUES(balance)"
         : "INSERT INTO donut_community_goal_mining_balances (goal_id, uuid, target_key, balance) VALUES (?, ?, ?, ?) "
            + "ON CONFLICT(goal_id, uuid, target_key) DO UPDATE SET balance = excluded.balance";
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         for (Map.Entry<CommunityGoal.MiningBalanceKey, Long> entry : balances.entrySet()) {
            CommunityGoal.MiningBalanceKey key = entry.getKey();
            if (key == null || key.uuid() == null || key.targetKey() == null || entry.getValue() == null) {
               continue;
            }
            statement.setString(1, goalId);
            statement.setString(2, key.uuid().toString());
            statement.setString(3, key.targetKey());
            statement.setLong(4, entry.getValue());
            statement.addBatch();
         }
         statement.executeBatch();
         return true;
      } catch (SQLException exception) {
         this.logger().warning("[CommunityGoals] Failed to save mining balances for " + goalId + ": " + exception.getMessage());
         return false;
      }
   }

   private Logger logger() {
      DonutSMPCore core = DonutSMPCore.getInstance();
      return core == null ? Logger.getLogger("OpenDonut") : core.getLogger();
   }

   public record StoredScore(UUID uuid, String playerName, long points) {
   }

   public record StoredMiningBalance(UUID uuid, String targetKey, long balance) {
   }
}
