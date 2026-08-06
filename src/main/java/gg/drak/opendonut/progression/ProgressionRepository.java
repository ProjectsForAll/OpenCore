package gg.drak.opendonut.progression;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.leaderboards.gui.LeaderboardEntry;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import skido.o0KoOo0o0K;

public final class ProgressionRepository {
   public ProgressionRepository() {
      this.createTables();
   }

   private void createTables() {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement players = connection.prepareStatement(
            "CREATE TABLE IF NOT EXISTS donut_progression_players ("
               + "uuid VARCHAR(36) PRIMARY KEY,"
               + "name VARCHAR(16) NOT NULL,"
               + "stars BIGINT NOT NULL DEFAULT 0,"
               + "counted_exp DOUBLE NOT NULL DEFAULT 0"
               + ")"
         );
         PreparedStatement stats = connection.prepareStatement(
            "CREATE TABLE IF NOT EXISTS donut_progression_stats ("
               + "uuid VARCHAR(36) NOT NULL,"
               + "type VARCHAR(64) NOT NULL,"
               + "value DOUBLE NOT NULL DEFAULT 0,"
               + "PRIMARY KEY (uuid, type)"
               + ")"
         );
         PreparedStatement skills = connection.prepareStatement(
            "CREATE TABLE IF NOT EXISTS donut_progression_skills ("
               + "uuid VARCHAR(36) NOT NULL,"
               + "skill VARCHAR(64) NOT NULL,"
               + "xp DOUBLE NOT NULL DEFAULT 0,"
               + "PRIMARY KEY (uuid, skill)"
               + ")"
         )
      ) {
         players.executeUpdate();
         stats.executeUpdate();
         skills.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().severe("[Progression] Failed to create tables: " + exception.getMessage());
      }
   }

   /** All known progression players (uuid → last known name). */
   public Map<UUID, String> listAllPlayers() {
      LinkedHashMap<UUID, String> players = new LinkedHashMap<>();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid, name FROM donut_progression_players"
         );
         ResultSet result = statement.executeQuery()
      ) {
         while (result.next()) {
            try {
               UUID uuid = UUID.fromString(result.getString("uuid"));
               String name = result.getString("name");
               players.put(uuid, name == null || name.isBlank() ? uuid.toString() : name);
            } catch (IllegalArgumentException ignored) {
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[Progression] Failed to list players: " + exception.getMessage()
         );
      }
      return players;
   }

   public ProgressionPlayerData load(UUID uuid) {
      ProgressionPlayerData data = null;
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT name FROM donut_progression_players WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               data = new ProgressionPlayerData(uuid, result.getString("name"));
               data.markClean();
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Progression] Failed to load player: " + exception.getMessage());
      }

      if (data == null) {
         return null;
      }

      this.loadStats(uuid, data);
      this.loadSkills(uuid, data);
      data.markClean();
      return data;
   }

   private void loadStats(UUID uuid, ProgressionPlayerData data) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT type, value FROM donut_progression_stats WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               try {
                  ProgressionStatType type = ProgressionStatType.valueOf(result.getString("type"));
                  data.getStats().put(type, result.getDouble("value"));
               } catch (IllegalArgumentException ignored) {
               }
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Progression] Failed to load stats: " + exception.getMessage());
      }
   }

   private void loadSkills(UUID uuid, ProgressionPlayerData data) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT skill, xp FROM donut_progression_skills WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               try {
                  SkillType skill = SkillType.valueOf(result.getString("skill"));
                  data.getSkillXp().put(skill, result.getDouble("xp"));
               } catch (IllegalArgumentException ignored) {
               }
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Progression] Failed to load skills: " + exception.getMessage());
      }
   }

   public List<LeaderboardEntry> getStatLeaderboard(ProgressionStatType type, int limit) {
      if (type == null || limit <= 0) {
         return List.of();
      }

      ArrayList<LeaderboardEntry> entries = new ArrayList<>(limit);
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT s.uuid, COALESCE(p.name, s.uuid) AS name, s.value "
               + "FROM donut_progression_stats s "
               + "LEFT JOIN donut_progression_players p ON p.uuid = s.uuid "
               + "WHERE s.type = ? "
               + "ORDER BY s.value DESC, name ASC LIMIT ?"
         )
      ) {
         statement.setString(1, type.name());
         statement.setInt(2, limit);
         try (ResultSet result = statement.executeQuery()) {
            int rank = 1;
            while (result.next()) {
               entries.add(LeaderboardEntry.of(
                  rank++,
                  UUID.fromString(result.getString("uuid")),
                  result.getString("name"),
                  result.getDouble("value")
               ));
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Progression] Failed to load stat leaderboard: " + exception.getMessage());
      }
      return entries;
   }

   public List<LeaderboardEntry> getWeightedExperienceLeaderboard(int limit) {
      if (limit <= 0) {
         return List.of();
      }

      StringBuilder weighted = new StringBuilder("SUM(CASE s.type ");
      for (ProgressionStatType type : ProgressionStatType.values()) {
         weighted
            .append("WHEN '")
            .append(type.name())
            .append("' THEN s.value * ")
            .append(type.getWeight())
            .append(' ');
      }
      weighted.append("ELSE 0 END)");

      String sql = "SELECT s.uuid, COALESCE(MAX(p.name), s.uuid) AS name, "
         + weighted
         + " AS weighted "
         + "FROM donut_progression_stats s "
         + "LEFT JOIN donut_progression_players p ON p.uuid = s.uuid "
         + "GROUP BY s.uuid "
         + "ORDER BY weighted DESC, name ASC LIMIT ?";

      ArrayList<LeaderboardEntry> entries = new ArrayList<>(limit);
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setInt(1, limit);
         try (ResultSet result = statement.executeQuery()) {
            int rank = 1;
            while (result.next()) {
               entries.add(LeaderboardEntry.of(
                  rank++,
                  UUID.fromString(result.getString("uuid")),
                  result.getString("name"),
                  result.getDouble("weighted")
               ));
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[Progression] Failed to load weighted exp leaderboard: " + exception.getMessage()
         );
      }
      return entries;
   }

   /** Persists name + stats + skills. Stars/counted_exp columns are written as 0 (legacy unused). */
   public void save(ProgressionPlayerData data) {
      if (data == null) {
         return;
      }

      UUID uuid = data.getUuid();
      String playerSql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_progression_players (uuid, name, stars, counted_exp) VALUES (?, ?, 0, 0)"
            + " ON DUPLICATE KEY UPDATE name = VALUES(name), stars = 0, counted_exp = 0"
         : "INSERT INTO donut_progression_players (uuid, name, stars, counted_exp) VALUES (?, ?, 0, 0)"
            + " ON CONFLICT(uuid) DO UPDATE SET name = excluded.name, stars = 0, counted_exp = 0";

      String statSql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_progression_stats (uuid, type, value) VALUES (?, ?, ?)"
            + " ON DUPLICATE KEY UPDATE value = VALUES(value)"
         : "INSERT INTO donut_progression_stats (uuid, type, value) VALUES (?, ?, ?)"
            + " ON CONFLICT(uuid, type) DO UPDATE SET value = excluded.value";

      String skillSql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_progression_skills (uuid, skill, xp) VALUES (?, ?, ?)"
            + " ON DUPLICATE KEY UPDATE xp = VALUES(xp)"
         : "INSERT INTO donut_progression_skills (uuid, skill, xp) VALUES (?, ?, ?)"
            + " ON CONFLICT(uuid, skill) DO UPDATE SET xp = excluded.xp";

      try (Connection connection = o0KoOo0o0K.getConnection()) {
         try (PreparedStatement statement = connection.prepareStatement(playerSql)) {
            statement.setString(1, uuid.toString());
            statement.setString(2, data.getName());
            statement.executeUpdate();
         }

         try (PreparedStatement statement = connection.prepareStatement(statSql)) {
            for (ProgressionStatType type : ProgressionStatType.values()) {
               statement.setString(1, uuid.toString());
               statement.setString(2, type.name());
               statement.setDouble(3, data.getStat(type));
               statement.addBatch();
            }
            statement.executeBatch();
         }

         try (PreparedStatement statement = connection.prepareStatement(skillSql)) {
            for (SkillType skill : SkillType.values()) {
               statement.setString(1, uuid.toString());
               statement.setString(2, skill.name());
               statement.setDouble(3, data.getSkillXp(skill));
               statement.addBatch();
            }
            statement.executeBatch();
         }

         data.markClean();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Progression] Failed to save player: " + exception.getMessage());
      }
   }

   /**
    * Vanilla mode: do not overwrite vanilla-backed counters; still persist name, skills,
    * and always-tracked stats (chat / joins / leaves) that have no vanilla total.
    */
   public void saveSkillsAndName(ProgressionPlayerData data) {
      if (data == null) {
         return;
      }

      UUID uuid = data.getUuid();
      String playerSql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_progression_players (uuid, name, stars, counted_exp) VALUES (?, ?, 0, 0)"
            + " ON DUPLICATE KEY UPDATE name = VALUES(name)"
         : "INSERT INTO donut_progression_players (uuid, name, stars, counted_exp) VALUES (?, ?, 0, 0)"
            + " ON CONFLICT(uuid) DO UPDATE SET name = excluded.name";

      String skillSql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_progression_skills (uuid, skill, xp) VALUES (?, ?, ?)"
            + " ON DUPLICATE KEY UPDATE xp = VALUES(xp)"
         : "INSERT INTO donut_progression_skills (uuid, skill, xp) VALUES (?, ?, ?)"
            + " ON CONFLICT(uuid, skill) DO UPDATE SET xp = excluded.xp";

      String statSql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_progression_stats (uuid, type, value) VALUES (?, ?, ?)"
            + " ON DUPLICATE KEY UPDATE value = VALUES(value)"
         : "INSERT INTO donut_progression_stats (uuid, type, value) VALUES (?, ?, ?)"
            + " ON CONFLICT(uuid, type) DO UPDATE SET value = excluded.value";

      try (Connection connection = o0KoOo0o0K.getConnection()) {
         try (PreparedStatement statement = connection.prepareStatement(playerSql)) {
            statement.setString(1, uuid.toString());
            statement.setString(2, data.getName());
            statement.executeUpdate();
         }

         try (PreparedStatement statement = connection.prepareStatement(statSql)) {
            for (ProgressionStatType type : ProgressionStatType.values()) {
               if (!type.isAlwaysTracked()) {
                  continue;
               }
               statement.setString(1, uuid.toString());
               statement.setString(2, type.name());
               statement.setDouble(3, data.getStat(type));
               statement.addBatch();
            }
            statement.executeBatch();
         }

         try (PreparedStatement statement = connection.prepareStatement(skillSql)) {
            for (SkillType skill : SkillType.values()) {
               statement.setString(1, uuid.toString());
               statement.setString(2, skill.name());
               statement.setDouble(3, data.getSkillXp(skill));
               statement.addBatch();
            }
            statement.executeBatch();
         }

         data.markClean();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Progression] Failed to save skills: " + exception.getMessage());
      }
   }
}
