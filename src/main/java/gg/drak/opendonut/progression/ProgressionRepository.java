package gg.drak.opendonut.progression;

import gg.drak.opendonut.DonutSMPCore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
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

   public ProgressionPlayerData load(UUID uuid) {
      ProgressionPlayerData data = null;
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT name, stars, counted_exp FROM donut_progression_players WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               data = new ProgressionPlayerData(uuid, result.getString("name"));
               data.setStars(result.getLong("stars"));
               data.setCountedExperience(result.getDouble("counted_exp"));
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

   public void save(ProgressionPlayerData data) {
      if (data == null) {
         return;
      }

      UUID uuid = data.getUuid();
      String playerSql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_progression_players (uuid, name, stars, counted_exp) VALUES (?, ?, ?, ?)"
            + " ON DUPLICATE KEY UPDATE name = VALUES(name), stars = VALUES(stars), counted_exp = VALUES(counted_exp)"
         : "INSERT INTO donut_progression_players (uuid, name, stars, counted_exp) VALUES (?, ?, ?, ?)"
            + " ON CONFLICT(uuid) DO UPDATE SET name = excluded.name, stars = excluded.stars, counted_exp = excluded.counted_exp";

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
            statement.setLong(3, data.getStars());
            statement.setDouble(4, data.getCountedExperience());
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
}
