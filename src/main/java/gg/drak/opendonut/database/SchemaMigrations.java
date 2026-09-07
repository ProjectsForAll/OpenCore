package gg.drak.opendonut.database;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.database.StatsSeasonTables.SeasonTable;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Logger;
import skido.o0KoOo0o0K;

/**
 * Ensures season-scoped stats tables exist and migrates legacy (pre-season) schemas
 * by stamping existing rows with the configured {@link SeasonConfig#current()} id.
 */
public final class SchemaMigrations {
   private static final AtomicBoolean POOL_SCHEMA_READY = new AtomicBoolean(false);

   private SchemaMigrations() {
   }

   public static void ensureStatsSeasonSchema() {
      if (POOL_SCHEMA_READY.get()) {
         return;
      }
      synchronized (SchemaMigrations.class) {
         if (POOL_SCHEMA_READY.get()) {
            return;
         }
         int seasonId = SeasonConfig.current();
         try (Connection connection = o0KoOo0o0K.getConnection()) {
            ensureStatsSeasonSchema(connection, o0KoOo0o0K.isMySql(), seasonId);
            POOL_SCHEMA_READY.set(true);
         } catch (SQLException exception) {
            logger().severe("[Database] Failed to migrate stats season schema: " + exception.getMessage());
         }
      }
   }

   public static void ensureStatsSeasonSchema(Connection connection, boolean mysql, int seasonId) throws SQLException {
      for (SeasonTable table : StatsSeasonTables.ALL) {
         ensureSeasonTable(connection, mysql, table, seasonId);
      }
      ensureLastStarLevelColumn(connection, mysql);
      ensureCollectionsLeaderboardIndex(connection, mysql);
      ensureLeaderboardValueIndex(connection, mysql);
   }

   private static void ensureLastStarLevelColumn(Connection connection, boolean mysql) throws SQLException {
      if (!tableExists(connection, mysql, "donut_progression_players")
         || columnExists(connection, mysql, "donut_progression_players", "last_star_level")) {
         return;
      }
      execute(
         connection,
         "ALTER TABLE donut_progression_players ADD COLUMN last_star_level BIGINT NOT NULL DEFAULT 0"
      );
      logger().info("[Database] Added donut_progression_players.last_star_level.");
   }

   public static void ensureSeasonTable(Connection connection, boolean mysql, SeasonTable table, int seasonId)
      throws SQLException {
      execute(connection, table.createTableSql());
      if (!tableExists(connection, mysql, table.tableName())) {
         return;
      }
      if (columnExists(connection, mysql, table.tableName(), "season_id")) {
         return;
      }

      String tempName = table.tableName() + "_season_mig";
      dropTableIfExists(connection, mysql, tempName);
      execute(connection, table.createTempTableSql(tempName));

      String copySql = "INSERT INTO " + tempName + " (" + table.allColumnsCsv() + ") "
         + "SELECT ?," + table.dataColumnsCsv() + " FROM " + table.tableName();
      try (PreparedStatement statement = connection.prepareStatement(copySql)) {
         statement.setInt(1, seasonId);
         statement.executeUpdate();
      }

      dropTableIfExists(connection, mysql, table.tableName());
      if (mysql) {
         execute(connection, "RENAME TABLE " + tempName + " TO " + table.tableName());
      } else {
         execute(connection, "ALTER TABLE " + tempName + " RENAME TO " + table.tableName());
      }

      logger().info(
         "[Database] Migrated " + table.tableName() + " to season-aware schema (stamped season_id=" + seasonId + ")"
      );
   }

   public static boolean tableExists(Connection connection, boolean mysql, String table) throws SQLException {
      String sql = mysql
         ? "SELECT 1 FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? LIMIT 1"
         : "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ? LIMIT 1";
      try (PreparedStatement statement = connection.prepareStatement(sql)) {
         statement.setString(1, table);
         try (ResultSet result = statement.executeQuery()) {
            return result.next();
         }
      }
   }

   public static boolean columnExists(Connection connection, boolean mysql, String table, String column)
      throws SQLException {
      String sql = mysql
         ? "SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ? LIMIT 1"
         : "SELECT 1 FROM pragma_table_info(?) WHERE name = ? LIMIT 1";
      try (PreparedStatement statement = connection.prepareStatement(sql)) {
         statement.setString(1, table);
         statement.setString(2, column);
         try (ResultSet result = statement.executeQuery()) {
            return result.next();
         }
      }
   }

   private static void ensureCollectionsLeaderboardIndex(Connection connection, boolean mysql) {
      try {
         if (mysql) {
            if (!indexExists(connection, "donut_collections", "idx_collections_leaderboard")) {
               execute(
                  connection,
                  "CREATE INDEX idx_collections_leaderboard ON donut_collections(season_id, collection_id, amount DESC)"
               );
            }
         } else {
            execute(
               connection,
               "CREATE INDEX IF NOT EXISTS idx_collections_leaderboard ON donut_collections(season_id, collection_id, amount DESC)"
            );
         }
      } catch (SQLException exception) {
         logger().warning("[Database] Collections index migration warning: " + exception.getMessage());
      }
   }

   private static void ensureLeaderboardValueIndex(Connection connection, boolean mysql) {
      try {
         if (mysql) {
            if (!indexExists(connection, "donut_leaderboard_stats", "idx_lb_stats_value")) {
               execute(
                  connection,
                  "CREATE INDEX idx_lb_stats_value ON donut_leaderboard_stats(season_id, leaderboard_id, value DESC)"
               );
            }
         } else {
            execute(
               connection,
               "CREATE INDEX IF NOT EXISTS idx_lb_stats_value ON donut_leaderboard_stats(season_id, leaderboard_id, value DESC)"
            );
         }
      } catch (SQLException exception) {
         logger().warning("[Database] Leaderboard index migration warning: " + exception.getMessage());
      }
   }

   private static boolean indexExists(Connection connection, String table, String index) throws SQLException {
      try (
         PreparedStatement check = connection.prepareStatement(
            "SELECT COUNT(*) FROM information_schema.statistics WHERE table_schema = DATABASE() "
               + "AND table_name = ? AND index_name = ?"
         )
      ) {
         check.setString(1, table);
         check.setString(2, index);
         try (ResultSet result = check.executeQuery()) {
            return result.next() && result.getInt(1) > 0;
         }
      }
   }

   private static void dropTableIfExists(Connection connection, boolean mysql, String table) throws SQLException {
      if (mysql) {
         execute(connection, "DROP TABLE IF EXISTS " + table);
      } else {
         execute(connection, "DROP TABLE IF EXISTS " + table);
      }
   }

   private static void execute(Connection connection, String sql) throws SQLException {
      try (Statement statement = connection.createStatement()) {
         statement.executeUpdate(sql);
      } catch (SQLException exception) {
         if (isIgnorableDdl(exception)) {
            return;
         }
         throw exception;
      }
   }

   private static boolean isIgnorableDdl(SQLException exception) {
      String message = exception.getMessage();
      if (message == null) {
         return false;
      }
      String lower = message.toLowerCase(Locale.ROOT);
      return lower.contains("duplicate column")
         || lower.contains("already exists")
         || lower.contains("duplicate key name");
   }

   private static Logger logger() {
      DonutSMPCore core = DonutSMPCore.getInstance();
      return core != null ? core.getLogger() : Logger.getLogger("OpenDonut");
   }
}
