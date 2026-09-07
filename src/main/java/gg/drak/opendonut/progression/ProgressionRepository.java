package gg.drak.opendonut.progression;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.database.SchemaMigrations;
import gg.drak.opendonut.database.SeasonConfig;
import gg.drak.opendonut.leaderboards.gui.LeaderboardEntry;
import gg.drak.opendonut.stats.StatsContainer;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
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
      SchemaMigrations.ensureStatsSeasonSchema();
   }

   /** All known progression players for the active season (uuid → last known name). */
   public Map<UUID, String> listAllPlayers() {
      LinkedHashMap<UUID, String> players = new LinkedHashMap<>();
      for (Map.Entry<UUID, PlayerIndexEntry> entry : this.loadPlayerIndex().entrySet()) {
         players.put(entry.getKey(), entry.getValue().name());
      }
      return players;
   }

   /** Lightweight player index used to resolve names and notification baselines. */
   public Map<UUID, PlayerIndexEntry> loadPlayerIndex() {
      LinkedHashMap<UUID, PlayerIndexEntry> players = new LinkedHashMap<>();
      int seasonId = SeasonConfig.current();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid, name, last_star_level FROM donut_progression_players WHERE season_id = ?"
         )
      ) {
         statement.setInt(1, seasonId);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               try {
                  UUID uuid = UUID.fromString(result.getString("uuid"));
                  String name = result.getString("name");
                  players.put(
                     uuid,
                     new PlayerIndexEntry(
                        name == null || name.isBlank() ? uuid.toString() : name,
                        Math.max(-1L, result.getLong("last_star_level"))
                     )
                  );
               } catch (IllegalArgumentException ignored) {
               }
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[Progression] Failed to load player index: " + exception.getMessage()
         );
      }
      return players;
   }

   public ProgressionPlayerData load(UUID uuid) {
      StatsContainer container = new StatsContainer(uuid, "");
      if (!this.loadInto(container)) {
         return null;
      }
      return new ProgressionPlayerData(container);
   }

   public boolean loadInto(StatsContainer container) {
      if (container == null) {
         return false;
      }
      UUID uuid = container.getUuid();
      boolean found = false;
      int seasonId = SeasonConfig.current();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT name, last_star_level FROM donut_progression_players WHERE season_id = ? AND uuid = ?"
         )
      ) {
         statement.setInt(1, seasonId);
         statement.setString(2, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               container.setName(result.getString("name"));
               container.setLastStarLevel(result.getLong("last_star_level"));
               found = true;
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Progression] Failed to load player: " + exception.getMessage());
      }

      this.loadStats(uuid, container);
      this.loadSkills(uuid, container);
      container.markClean();
      return found;
   }

   public Map<UUID, Map<ProgressionStatType, Double>> loadAllStats() {
      HashMap<UUID, Map<ProgressionStatType, Double>> all = new HashMap<>();
      int seasonId = SeasonConfig.current();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid, type, value FROM donut_progression_stats WHERE season_id = ?"
         )
      ) {
         statement.setInt(1, seasonId);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               try {
                  UUID uuid = UUID.fromString(result.getString("uuid"));
                  ProgressionStatType type = ProgressionStatType.valueOf(result.getString("type"));
                  all.computeIfAbsent(uuid, ignored -> new EnumMap<>(ProgressionStatType.class))
                     .put(type, result.getDouble("value"));
               } catch (IllegalArgumentException ignored) {
               }
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Progression] Failed to load all stats: " + exception.getMessage());
      }
      return all;
   }

   public Map<UUID, Map<SkillType, Double>> loadAllSkills() {
      HashMap<UUID, Map<SkillType, Double>> all = new HashMap<>();
      int seasonId = SeasonConfig.current();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid, skill, xp FROM donut_progression_skills WHERE season_id = ?"
         )
      ) {
         statement.setInt(1, seasonId);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               try {
                  UUID uuid = UUID.fromString(result.getString("uuid"));
                  SkillType skill = SkillType.valueOf(result.getString("skill"));
                  all.computeIfAbsent(uuid, ignored -> new EnumMap<>(SkillType.class))
                     .put(skill, result.getDouble("xp"));
               } catch (IllegalArgumentException ignored) {
               }
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Progression] Failed to load all skills: " + exception.getMessage());
      }
      return all;
   }

   private void loadStats(UUID uuid, StatsContainer container) {
      int seasonId = SeasonConfig.current();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT type, value FROM donut_progression_stats WHERE season_id = ? AND uuid = ?"
         )
      ) {
         statement.setInt(1, seasonId);
         statement.setString(2, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               try {
                  ProgressionStatType type = ProgressionStatType.valueOf(result.getString("type"));
                  container.setProgression(type, result.getDouble("value"));
               } catch (IllegalArgumentException ignored) {
               }
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Progression] Failed to load stats: " + exception.getMessage());
      }
   }

   private void loadSkills(UUID uuid, StatsContainer container) {
      int seasonId = SeasonConfig.current();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT skill, xp FROM donut_progression_skills WHERE season_id = ? AND uuid = ?"
         )
      ) {
         statement.setInt(1, seasonId);
         statement.setString(2, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               try {
                  SkillType skill = SkillType.valueOf(result.getString("skill"));
                  container.setSkillXp(skill, result.getDouble("xp"));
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

      int seasonId = SeasonConfig.current();
      ArrayList<LeaderboardEntry> entries = new ArrayList<>(limit);
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT s.uuid, COALESCE(p.name, s.uuid) AS name, s.value "
               + "FROM donut_progression_stats s "
               + "LEFT JOIN donut_progression_players p ON p.uuid = s.uuid AND p.season_id = s.season_id "
               + "WHERE s.season_id = ? AND s.type = ? "
               + "ORDER BY s.value DESC, name ASC LIMIT ?"
         )
      ) {
         statement.setInt(1, seasonId);
         statement.setString(2, type.name());
         statement.setInt(3, limit);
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
         + "LEFT JOIN donut_progression_players p ON p.uuid = s.uuid AND p.season_id = s.season_id "
         + "WHERE s.season_id = ? "
         + "GROUP BY s.uuid "
         + "ORDER BY weighted DESC, name ASC LIMIT ?";

      int seasonId = SeasonConfig.current();
      ArrayList<LeaderboardEntry> entries = new ArrayList<>(limit);
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setInt(1, seasonId);
         statement.setInt(2, limit);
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

   /** Persists name + stats + skills + the notification baseline. */
   public boolean save(ProgressionPlayerData data) {
      return data != null && this.save(data.stats());
   }

   public boolean save(StatsContainer data) {
      if (data == null) {
         return false;
      }

      UUID uuid = data.getUuid();
      int seasonId = SeasonConfig.current();
      String playerSql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_progression_players (season_id, uuid, name, stars, counted_exp, last_star_level) VALUES (?, ?, ?, 0, 0, ?)"
            + " ON DUPLICATE KEY UPDATE name = VALUES(name), stars = 0, counted_exp = 0, last_star_level = VALUES(last_star_level)"
         : "INSERT INTO donut_progression_players (season_id, uuid, name, stars, counted_exp, last_star_level) VALUES (?, ?, ?, 0, 0, ?)"
            + " ON CONFLICT(season_id, uuid) DO UPDATE SET name = excluded.name, stars = 0, counted_exp = 0, last_star_level = excluded.last_star_level";

      String statSql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_progression_stats (season_id, uuid, type, value) VALUES (?, ?, ?, ?)"
            + " ON DUPLICATE KEY UPDATE value = VALUES(value)"
         : "INSERT INTO donut_progression_stats (season_id, uuid, type, value) VALUES (?, ?, ?, ?)"
            + " ON CONFLICT(season_id, uuid, type) DO UPDATE SET value = excluded.value";

      String skillSql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_progression_skills (season_id, uuid, skill, xp) VALUES (?, ?, ?, ?)"
            + " ON DUPLICATE KEY UPDATE xp = VALUES(xp)"
         : "INSERT INTO donut_progression_skills (season_id, uuid, skill, xp) VALUES (?, ?, ?, ?)"
            + " ON CONFLICT(season_id, uuid, skill) DO UPDATE SET xp = excluded.xp";

      try (Connection connection = o0KoOo0o0K.getConnection()) {
         try (PreparedStatement statement = connection.prepareStatement(playerSql)) {
            statement.setInt(1, seasonId);
            statement.setString(2, uuid.toString());
            statement.setString(3, data.getName());
            statement.setLong(4, data.getLastStarLevel());
            statement.executeUpdate();
         }

         try (PreparedStatement statement = connection.prepareStatement(statSql)) {
            for (ProgressionStatType type : ProgressionStatType.values()) {
               statement.setInt(1, seasonId);
               statement.setString(2, uuid.toString());
               statement.setString(3, type.name());
               statement.setDouble(4, data.getProgression(type));
               statement.addBatch();
            }
            statement.executeBatch();
         }

         try (PreparedStatement statement = connection.prepareStatement(skillSql)) {
            for (SkillType skill : SkillType.values()) {
               statement.setInt(1, seasonId);
               statement.setString(2, uuid.toString());
               statement.setString(3, skill.name());
               statement.setDouble(4, data.getSkillXp(skill));
               statement.addBatch();
            }
            statement.executeBatch();
         }

         return true;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Progression] Failed to save player: " + exception.getMessage());
         return false;
      }
   }

   /**
    * Vanilla mode: do not overwrite vanilla-backed counters; still persist name, skills,
    * and always-tracked stats (chat / joins / leaves) that have no vanilla total.
    */
   public boolean saveSkillsAndName(ProgressionPlayerData data) {
      if (data == null) {
         return false;
      }

      UUID uuid = data.getUuid();
      int seasonId = SeasonConfig.current();
      String playerSql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_progression_players (season_id, uuid, name, stars, counted_exp, last_star_level) VALUES (?, ?, ?, 0, 0, ?)"
            + " ON DUPLICATE KEY UPDATE name = VALUES(name), last_star_level = VALUES(last_star_level)"
         : "INSERT INTO donut_progression_players (season_id, uuid, name, stars, counted_exp, last_star_level) VALUES (?, ?, ?, 0, 0, ?)"
            + " ON CONFLICT(season_id, uuid) DO UPDATE SET name = excluded.name, last_star_level = excluded.last_star_level";

      String skillSql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_progression_skills (season_id, uuid, skill, xp) VALUES (?, ?, ?, ?)"
            + " ON DUPLICATE KEY UPDATE xp = VALUES(xp)"
         : "INSERT INTO donut_progression_skills (season_id, uuid, skill, xp) VALUES (?, ?, ?, ?)"
            + " ON CONFLICT(season_id, uuid, skill) DO UPDATE SET xp = excluded.xp";

      String statSql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_progression_stats (season_id, uuid, type, value) VALUES (?, ?, ?, ?)"
            + " ON DUPLICATE KEY UPDATE value = VALUES(value)"
         : "INSERT INTO donut_progression_stats (season_id, uuid, type, value) VALUES (?, ?, ?, ?)"
            + " ON CONFLICT(season_id, uuid, type) DO UPDATE SET value = excluded.value";

      try (Connection connection = o0KoOo0o0K.getConnection()) {
         try (PreparedStatement statement = connection.prepareStatement(playerSql)) {
            statement.setInt(1, seasonId);
            statement.setString(2, uuid.toString());
            statement.setString(3, data.getName());
            statement.setLong(4, data.getLastStarLevel());
            statement.executeUpdate();
         }

         try (PreparedStatement statement = connection.prepareStatement(statSql)) {
            for (ProgressionStatType type : ProgressionStatType.values()) {
               if (!type.isAlwaysTracked()) {
                  continue;
               }
               statement.setInt(1, seasonId);
               statement.setString(2, uuid.toString());
               statement.setString(3, type.name());
               statement.setDouble(4, data.getStat(type));
               statement.addBatch();
            }
            statement.executeBatch();
         }

         try (PreparedStatement statement = connection.prepareStatement(skillSql)) {
            for (SkillType skill : SkillType.values()) {
               statement.setInt(1, seasonId);
               statement.setString(2, uuid.toString());
               statement.setString(3, skill.name());
               statement.setDouble(4, data.getSkillXp(skill));
               statement.addBatch();
            }
            statement.executeBatch();
         }

         return true;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Progression] Failed to save skills: " + exception.getMessage());
         return false;
      }
   }

   public record PlayerIndexEntry(String name, long lastStarLevel) {
   }
}
