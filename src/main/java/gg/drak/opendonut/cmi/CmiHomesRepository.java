package gg.drak.opendonut.cmi;

import gg.drak.opendonut.DonutSMPCore;
import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class CmiHomesRepository {
   private static final String DEFAULT_PATH = "plugins/CMI/cmi.sqlite.db";

   private final DonutSMPCore plugin;
   private final File databaseFile;
   private UserTableSchema schema;

   public CmiHomesRepository(DonutSMPCore plugin) {
      this.plugin = plugin;
      String configuredPath = plugin.getConfig().getString("cmi-homes.database-path", DEFAULT_PATH);
      this.databaseFile = new File(plugin.getServer().getWorldContainer(), configuredPath);
      this.schema = detectSchema();
   }

   public boolean isAvailable() {
      return databaseFile.isFile() && schema != null;
   }

   public File getDatabaseFile() {
      return databaseFile;
   }

   public Optional<CmiPlayerHomes> findByUuid(UUID uuid) {
      if (!isAvailable()) {
         return Optional.empty();
      }

      for (String uuidValue : uuidVariants(uuid)) {
         Optional<CmiPlayerHomes> result = queryPlayerHomes(
            "SELECT " + schema.usernameColumn() + ", " + schema.homesColumn()
               + " FROM " + schema.tableName()
               + " WHERE " + schema.uuidColumn() + " = ? LIMIT 1",
            statement -> statement.setString(1, uuidValue)
         );
         if (result.isPresent()) {
            return result;
         }
      }

      return Optional.empty();
   }

   public Optional<CmiPlayerHomes> findByUsername(String username) {
      if (!isAvailable()) {
         return Optional.empty();
      }

      return queryPlayerHomes(
         "SELECT " + schema.usernameColumn() + ", " + schema.homesColumn()
            + " FROM " + schema.tableName()
            + " WHERE LOWER(" + schema.usernameColumn() + ") = LOWER(?) LIMIT 1",
         statement -> statement.setString(1, username)
      );
   }

   private Optional<CmiPlayerHomes> queryPlayerHomes(String sql, StatementBinder binder) {
      try (
         Connection connection = openReadOnlyConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         binder.bind(statement);
         try (ResultSet result = statement.executeQuery()) {
            if (!result.next()) {
               return Optional.empty();
            }
            String resolvedName = result.getString(1);
            String homesRaw = result.getString(2);
            return Optional.of(new CmiPlayerHomes(resolvedName, CmiHomesParser.parseHomes(homesRaw)));
         }
      } catch (SQLException exception) {
         plugin.getLogger().warning(
            "[CmiHomes] Failed to query homes: " + exception.getMessage()
         );
         return Optional.empty();
      }
   }

   private UserTableSchema detectSchema() {
      if (!databaseFile.isFile()) {
         return null;
      }

      try (
         Connection connection = openReadOnlyConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT name FROM sqlite_master WHERE type='table' AND name IN ('CMI_users', 'users')"
         );
         ResultSet tables = statement.executeQuery()
      ) {
         String tableName = null;
         while (tables.next()) {
            String name = tables.getString(1);
            if ("CMI_users".equalsIgnoreCase(name)) {
               tableName = name;
               break;
            }
            tableName = name;
         }

         if (tableName == null) {
            plugin.getLogger().warning("[CmiHomes] No CMI users table found in " + databaseFile.getPath());
            return null;
         }

         String uuidColumn = findColumn(connection, tableName, "player_uuid");
         String usernameColumn = findColumn(connection, tableName, "username", "userName");
         String homesColumn = findColumn(connection, tableName, "Homes", "homes");
         if (uuidColumn == null || usernameColumn == null || homesColumn == null) {
            plugin.getLogger().warning(
               "[CmiHomes] Could not detect required columns in table " + tableName
                  + " (uuid=" + uuidColumn + ", username=" + usernameColumn + ", homes=" + homesColumn + ")"
            );
            return null;
         }

         return new UserTableSchema(tableName, uuidColumn, usernameColumn, homesColumn);
      } catch (SQLException exception) {
         plugin.getLogger().warning(
            "[CmiHomes] Failed to inspect database schema: " + exception.getMessage()
         );
         return null;
      }
   }

   private static String findColumn(Connection connection, String tableName, String... candidates)
      throws SQLException {
      ArrayList<String> columns = new ArrayList<>();
      try (
         PreparedStatement statement = connection.prepareStatement("PRAGMA table_info(" + tableName + ")");
         ResultSet result = statement.executeQuery()
      ) {
         while (result.next()) {
            columns.add(result.getString("name"));
         }
      }

      for (String candidate : candidates) {
         for (String column : columns) {
            if (candidate.equalsIgnoreCase(column)) {
               return column;
            }
         }
      }
      return null;
   }

   private static List<String> uuidVariants(UUID uuid) {
      String dashed = uuid.toString();
      String compact = dashed.replace("-", "");
      if (dashed.equalsIgnoreCase(compact)) {
         return List.of(dashed);
      }
      return List.of(dashed, compact);
   }

   private Connection openReadOnlyConnection() throws SQLException {
      String url = "jdbc:sqlite:file:" + databaseFile.getAbsolutePath().replace('\\', '/') + "?mode=ro&nolock=1";
      return DriverManager.getConnection(url);
   }

   public record CmiPlayerHomes(String username, List<CmiHome> homes) {
      public CmiPlayerHomes {
         username = username == null ? "Unknown" : username;
         homes = homes == null ? List.of() : List.copyOf(homes);
      }

      public boolean hasHomes() {
         return !homes.isEmpty();
      }
   }

   private record UserTableSchema(String tableName, String uuidColumn, String usernameColumn, String homesColumn) {
   }

   @FunctionalInterface
   private interface StatementBinder {
      void bind(PreparedStatement statement) throws SQLException;
   }
}
