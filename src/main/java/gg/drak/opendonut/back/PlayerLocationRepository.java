package gg.drak.opendonut.back;

import gg.drak.opendonut.DonutSMPCore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import skido.o0KoOo0o0K;

/**
 * Persists logout, {@code /back}, and {@code /dback} coordinates so staff can
 * {@code /tp} to offline players and so those locations survive reconnects.
 */
public final class PlayerLocationRepository {
   public enum Kind {
      LOGOUT,
      BACK,
      DEATH
   }

   public PlayerLocationRepository() {
      createTable();
   }

   private void createTable() {
      String sql = "CREATE TABLE IF NOT EXISTS donut_player_locations ("
         + "uuid VARCHAR(36) NOT NULL,"
         + "kind VARCHAR(16) NOT NULL,"
         + "world VARCHAR(64) NOT NULL,"
         + "x DOUBLE NOT NULL,"
         + "y DOUBLE NOT NULL,"
         + "z DOUBLE NOT NULL,"
         + "yaw FLOAT NOT NULL,"
         + "pitch FLOAT NOT NULL,"
         + "PRIMARY KEY (uuid, kind)"
         + ")";
      execute(sql);
   }

   private void execute(String sql) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore plugin = DonutSMPCore.getInstance();
         if (plugin != null) {
            plugin.getLogger().warning("[PlayerLocations] Failed to create table: " + exception.getMessage());
         }
      }
   }

   public void save(UUID uuid, Kind kind, Location location) {
      if (uuid == null || kind == null || location == null || location.getWorld() == null) {
         return;
      }
      String world = location.getWorld().getName();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sqliteUpsert())
      ) {
         bind(statement, uuid, kind, world, location);
         statement.executeUpdate();
      } catch (SQLException exception) {
         if (o0KoOo0o0K.isMySql()) {
            saveMysql(uuid, kind, world, location);
         } else {
            warn("save " + kind + " for " + uuid, exception);
         }
      }
   }

   private void saveMysql(UUID uuid, Kind kind, String world, Location location) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(mysqlUpsert())
      ) {
         bind(statement, uuid, kind, world, location);
         statement.executeUpdate();
      } catch (SQLException exception) {
         warn("save " + kind + " for " + uuid, exception);
      }
   }

   public void delete(UUID uuid, Kind kind) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "DELETE FROM donut_player_locations WHERE uuid = ? AND kind = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         statement.setString(2, kind.name());
         statement.executeUpdate();
      } catch (SQLException exception) {
         warn("delete " + kind + " for " + uuid, exception);
      }
   }

   public Optional<Location> load(UUID uuid, Kind kind) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT world, x, y, z, yaw, pitch FROM donut_player_locations WHERE uuid = ? AND kind = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         statement.setString(2, kind.name());
         try (ResultSet result = statement.executeQuery()) {
            if (!result.next()) {
               return Optional.empty();
            }
            return toLocation(result);
         }
      } catch (SQLException exception) {
         warn("load " + kind + " for " + uuid, exception);
         return Optional.empty();
      }
   }

   public Map<Kind, Location> loadAll(UUID uuid) {
      EnumMap<Kind, Location> locations = new EnumMap<>(Kind.class);
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT kind, world, x, y, z, yaw, pitch FROM donut_player_locations WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               Kind kind;
               try {
                  kind = Kind.valueOf(result.getString("kind"));
               } catch (IllegalArgumentException ignored) {
                  continue;
               }
               toLocation(result).ifPresent(location -> locations.put(kind, location));
            }
         }
      } catch (SQLException exception) {
         warn("load all for " + uuid, exception);
      }
      return locations;
   }

   private static String sqliteUpsert() {
      return "INSERT INTO donut_player_locations (uuid, kind, world, x, y, z, yaw, pitch) "
         + "VALUES (?, ?, ?, ?, ?, ?, ?, ?) "
         + "ON CONFLICT(uuid, kind) DO UPDATE SET "
         + "world = excluded.world, x = excluded.x, y = excluded.y, z = excluded.z, "
         + "yaw = excluded.yaw, pitch = excluded.pitch";
   }

   private static String mysqlUpsert() {
      return "INSERT INTO donut_player_locations (uuid, kind, world, x, y, z, yaw, pitch) "
         + "VALUES (?, ?, ?, ?, ?, ?, ?, ?) "
         + "ON DUPLICATE KEY UPDATE "
         + "world = VALUES(world), x = VALUES(x), y = VALUES(y), z = VALUES(z), "
         + "yaw = VALUES(yaw), pitch = VALUES(pitch)";
   }

   private static void bind(
      PreparedStatement statement, UUID uuid, Kind kind, String world, Location location
   ) throws SQLException {
      statement.setString(1, uuid.toString());
      statement.setString(2, kind.name());
      statement.setString(3, world);
      statement.setDouble(4, location.getX());
      statement.setDouble(5, location.getY());
      statement.setDouble(6, location.getZ());
      statement.setFloat(7, location.getYaw());
      statement.setFloat(8, location.getPitch());
   }

   private static Optional<Location> toLocation(ResultSet result) throws SQLException {
      World world = Bukkit.getWorld(result.getString("world"));
      if (world == null) {
         return Optional.empty();
      }
      return Optional.of(new Location(
         world,
         result.getDouble("x"),
         result.getDouble("y"),
         result.getDouble("z"),
         result.getFloat("yaw"),
         result.getFloat("pitch")
      ));
   }

   private static void warn(String action, SQLException exception) {
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      if (plugin != null) {
         plugin.getLogger().warning("[PlayerLocations] Failed to " + action + ": " + exception.getMessage());
      }
   }
}
