package gg.drak.opendonut.database;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.database.StatsSeasonTables.SeasonTable;
import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;
import java.util.logging.Logger;
import org.bukkit.configuration.file.FileConfiguration;
import skido.o0KoOo0o0K;

/**
 * Copies season-scoped stats tables from a secondary engine into the active pool database.
 */
public final class SeasonDataMigrator {
   public enum Engine {
      SQLITE,
      MYSQL;

      public static Engine parse(String raw) {
         if (raw == null) {
            return null;
         }
         return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "SQLITE" -> SQLITE;
            case "MYSQL" -> MYSQL;
            default -> null;
         };
      }
   }

   public record MigrateResult(boolean success, String message, int tablesCopied, long rowsCopied) {
   }

   private SeasonDataMigrator() {
   }

   public static Engine activeEngine() {
      if (o0KoOo0o0K.isMongoDB()) {
         return null;
      }
      return o0KoOo0o0K.isMySql() ? Engine.MYSQL : Engine.SQLITE;
   }

   public static MigrateResult migrate(Engine source, int seasonId) {
      if (seasonId < 1) {
         return new MigrateResult(false, "Season id must be >= 1.", 0, 0L);
      }
      if (o0KoOo0o0K.isMongoDB()) {
         return new MigrateResult(false, "Database migrate is not supported while database.type is mongodb.", 0, 0L);
      }

      Engine destination = activeEngine();
      if (destination == null) {
         return new MigrateResult(false, "Active database engine is unsupported.", 0, 0L);
      }
      if (source == destination) {
         return new MigrateResult(
            false,
            "Source " + source + " matches the active database.type. Migrate from the other engine.",
            0,
            0L
         );
      }

      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null) {
         return new MigrateResult(false, "Plugin is not enabled.", 0, 0L);
      }

      Logger logger = core.getLogger();
      logger.info("[DonutDB] Migrating stats from " + source + " -> " + destination + " as season_id=" + seasonId);

      try (
         Connection sourceConnection = openSecondary(source, core);
         Connection destConnection = o0KoOo0o0K.getConnection()
      ) {
         SchemaMigrations.ensureStatsSeasonSchema(destConnection, destination == Engine.MYSQL, SeasonConfig.current());

         int tablesCopied = 0;
         long rowsCopied = 0L;
         for (SeasonTable table : StatsSeasonTables.ALL) {
            if (!SchemaMigrations.tableExists(sourceConnection, source == Engine.MYSQL, table.tableName())) {
               logger.info("[DonutDB] Skipping missing source table " + table.tableName());
               continue;
            }
            long copied = copyTable(
               sourceConnection,
               source == Engine.MYSQL,
               destConnection,
               destination == Engine.MYSQL,
               table,
               seasonId
            );
            tablesCopied++;
            rowsCopied += copied;
            logger.info("[DonutDB] Copied " + copied + " row(s) for " + table.tableName());
         }

         String message = "Migrated " + tablesCopied + " table(s), " + rowsCopied + " row(s) from "
            + source + " into " + destination + " as season " + seasonId + ".";
         return new MigrateResult(true, message, tablesCopied, rowsCopied);
      } catch (SQLException exception) {
         logger.warning("[DonutDB] Migration failed: " + exception.getMessage());
         return new MigrateResult(false, "Migration failed: " + exception.getMessage(), 0, 0L);
      }
   }

   private static long copyTable(
      Connection source,
      boolean sourceMysql,
      Connection dest,
      boolean destMysql,
      SeasonTable table,
      int seasonId
   ) throws SQLException {
      boolean sourceHasSeason = SchemaMigrations.columnExists(source, sourceMysql, table.tableName(), "season_id");
      String selectSql = sourceHasSeason
         ? "SELECT " + table.dataColumnsCsv() + " FROM " + table.tableName() + " WHERE season_id = ?"
         : "SELECT " + table.dataColumnsCsv() + " FROM " + table.tableName();

      String placeholders = "?" + ",?".repeat(table.dataColumns().length);
      String insertSql = destMysql
         ? "INSERT INTO " + table.tableName() + " (" + table.allColumnsCsv() + ") VALUES (" + placeholders + ") "
            + "ON DUPLICATE KEY UPDATE " + mysqlUpdateAssignments(table)
         : "INSERT INTO " + table.tableName() + " (" + table.allColumnsCsv() + ") VALUES (" + placeholders + ") "
            + "ON CONFLICT(" + conflictColumns(table) + ") DO UPDATE SET " + sqliteUpdateAssignments(table);

      long copied = 0L;
      try (
         PreparedStatement select = source.prepareStatement(selectSql);
         PreparedStatement insert = dest.prepareStatement(insertSql)
      ) {
         if (sourceHasSeason) {
            select.setInt(1, seasonId);
         }
         try (ResultSet result = select.executeQuery()) {
            while (result.next()) {
               insert.setInt(1, seasonId);
               for (int i = 0; i < table.dataColumns().length; i++) {
                  insert.setObject(i + 2, result.getObject(table.dataColumns()[i]));
               }
               insert.addBatch();
               copied++;
               if (copied % 256 == 0) {
                  insert.executeBatch();
                  insert.clearBatch();
               }
            }
            if (copied % 256 != 0) {
               insert.executeBatch();
            }
         }
      }
      return copied;
   }

   private static String conflictColumns(SeasonTable table) {
      return switch (table.tableName()) {
         case "donut_progression_players", "player_stats" -> "season_id, uuid";
         case "donut_progression_stats" -> "season_id, uuid, type";
         case "donut_progression_skills" -> "season_id, uuid, skill";
         case "donut_collections" -> "season_id, uuid, collection_id";
         case "donut_collection_tier_claims" -> "season_id, uuid, collection_id, tier";
         case "donut_leaderboard_stats" -> "season_id, leaderboard_id, uuid";
         default -> "season_id, uuid";
      };
   }

   private static String mysqlUpdateAssignments(SeasonTable table) {
      StringBuilder builder = new StringBuilder();
      for (String column : table.dataColumns()) {
         if ("uuid".equals(column) || "type".equals(column) || "skill".equals(column)
            || "collection_id".equals(column) || "tier".equals(column) || "leaderboard_id".equals(column)) {
            continue;
         }
         if (!builder.isEmpty()) {
            builder.append(", ");
         }
         builder.append(column).append(" = VALUES(").append(column).append(')');
      }
      if (builder.isEmpty()) {
         // PK-only tables still need a no-op assignment for valid SQL; touch a non-key column if any.
         return table.dataColumns()[0] + " = VALUES(" + table.dataColumns()[0] + ")";
      }
      return builder.toString();
   }

   private static String sqliteUpdateAssignments(SeasonTable table) {
      StringBuilder builder = new StringBuilder();
      for (String column : table.dataColumns()) {
         if ("uuid".equals(column) || "type".equals(column) || "skill".equals(column)
            || "collection_id".equals(column) || "tier".equals(column) || "leaderboard_id".equals(column)) {
            continue;
         }
         if (!builder.isEmpty()) {
            builder.append(", ");
         }
         builder.append(column).append(" = excluded.").append(column);
      }
      if (builder.isEmpty()) {
         return table.dataColumns()[0] + " = excluded." + table.dataColumns()[0];
      }
      return builder.toString();
   }

   private static Connection openSecondary(Engine engine, DonutSMPCore core) throws SQLException {
      FileConfiguration config = core.getConfig();
      if (engine == Engine.SQLITE) {
         File dbFile = new File(core.getDataFolder(), "database.db");
         if (!dbFile.isFile()) {
            throw new SQLException("SQLite database file not found: " + dbFile.getAbsolutePath());
         }
         String url = "jdbc:sqlite:file:" + dbFile.getAbsolutePath().replace('\\', '/') + "?mode=ro";
         Connection connection = DriverManager.getConnection(url);
         try (Statement pragma = connection.createStatement()) {
            pragma.execute("PRAGMA busy_timeout = 5000");
         }
         return connection;
      }

      String host = config.getString("database.mysql.host", "localhost");
      int port = config.getInt("database.mysql.port", 3306);
      String database = config.getString("database.mysql.database", "donutsmp");
      String username = config.getString("database.mysql.username", "root");
      String password = config.getString("database.mysql.password", "");
      boolean useSsl = config.getBoolean("database.mysql.useSSL", false);
      String url = "jdbc:mysql://" + host + ":" + port + "/" + database
         + "?useSSL=" + useSsl
         + "&allowPublicKeyRetrieval=true"
         + "&characterEncoding=utf8";
      return DriverManager.getConnection(url, username, password);
   }
}
