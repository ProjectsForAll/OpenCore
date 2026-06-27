package gg.drak.opendonut.staff.offline;

import gg.drak.opendonut.DonutSMPCore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;
import skido.o0KoOo0o0K;

public final class StaffOfflineStateRepository {
   public StaffOfflineStateRepository() {
      createTable();
   }

   private void createTable() {
      String sql = o0KoOo0o0K.isMySql()
         ? "CREATE TABLE IF NOT EXISTS donut_staff_offline_state ("
            + "uuid VARCHAR(36) PRIMARY KEY,"
            + "god_mode TINYINT NULL,"
            + "fly_enabled TINYINT NULL,"
            + "fly_speed FLOAT NULL,"
            + "gamemode INT NULL,"
            + "heal_on_join TINYINT NOT NULL DEFAULT 0,"
            + "feed_on_join TINYINT NOT NULL DEFAULT 0,"
            + "air_on_join TINYINT NOT NULL DEFAULT 0,"
            + "pending_world VARCHAR(64) NULL,"
            + "pending_x DOUBLE NULL,"
            + "pending_y DOUBLE NULL,"
            + "pending_z DOUBLE NULL,"
            + "pending_yaw FLOAT NULL,"
            + "pending_pitch FLOAT NULL"
            + ")"
         : "CREATE TABLE IF NOT EXISTS donut_staff_offline_state ("
            + "uuid VARCHAR(36) PRIMARY KEY,"
            + "god_mode INTEGER NULL,"
            + "fly_enabled INTEGER NULL,"
            + "fly_speed REAL NULL,"
            + "gamemode INTEGER NULL,"
            + "heal_on_join INTEGER NOT NULL DEFAULT 0,"
            + "feed_on_join INTEGER NOT NULL DEFAULT 0,"
            + "air_on_join INTEGER NOT NULL DEFAULT 0,"
            + "pending_world TEXT NULL,"
            + "pending_x REAL NULL,"
            + "pending_y REAL NULL,"
            + "pending_z REAL NULL,"
            + "pending_yaw REAL NULL,"
            + "pending_pitch REAL NULL"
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
         DonutSMPCore.getInstance().getLogger().warning(
            "[StaffOffline] Failed to create table: " + exception.getMessage()
         );
      }
   }

   public Optional<Boolean> loadGodMode(UUID uuid) {
      return loadNullableBoolean(uuid, "god_mode");
   }

   public void saveGodMode(UUID uuid, boolean enabled) {
      upsertBoolean(uuid, "god_mode", enabled);
   }

   public Optional<Boolean> loadFlyEnabled(UUID uuid) {
      return loadNullableBoolean(uuid, "fly_enabled");
   }

   public void saveFlyEnabled(UUID uuid, boolean enabled) {
      upsertBoolean(uuid, "fly_enabled", enabled);
   }

   public Optional<Float> loadFlySpeed(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT fly_speed FROM donut_staff_offline_state WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (!result.next() || result.getObject("fly_speed") == null) {
               return Optional.empty();
            }
            return Optional.of(result.getFloat("fly_speed"));
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[StaffOffline] Failed to load fly speed for " + uuid + ": " + exception.getMessage()
         );
         return Optional.empty();
      }
   }

   public void saveFlySpeed(UUID uuid, float speed) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO donut_staff_offline_state (uuid, fly_speed) VALUES (?, ?) "
               + "ON CONFLICT(uuid) DO UPDATE SET fly_speed = excluded.fly_speed"
         )
      ) {
         statement.setString(1, uuid.toString());
         statement.setFloat(2, speed);
         statement.executeUpdate();
      } catch (SQLException exception) {
         if (o0KoOo0o0K.isMySql()) {
            executeMysqlFlySpeed(uuid, speed);
         } else {
            DonutSMPCore.getInstance().getLogger().warning(
               "[StaffOffline] Failed to save fly speed for " + uuid + ": " + exception.getMessage()
            );
         }
      }
   }

   private void executeMysqlFlySpeed(UUID uuid, float speed) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO donut_staff_offline_state (uuid, fly_speed) VALUES (?, ?) "
               + "ON DUPLICATE KEY UPDATE fly_speed = VALUES(fly_speed)"
         )
      ) {
         statement.setString(1, uuid.toString());
         statement.setFloat(2, speed);
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[StaffOffline] Failed to save fly speed for " + uuid + ": " + exception.getMessage()
         );
      }
   }

   public Optional<Integer> loadGamemode(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT gamemode FROM donut_staff_offline_state WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (!result.next() || result.getObject("gamemode") == null) {
               return Optional.empty();
            }
            return Optional.of(result.getInt("gamemode"));
         }
      } catch (SQLException exception) {
         return Optional.empty();
      }
   }

   public void saveGamemode(UUID uuid, int gamemode) {
      upsertInteger(uuid, "gamemode", gamemode);
   }

   public void queueHealOnJoin(UUID uuid) {
      upsertFlag(uuid, "heal_on_join", true);
   }

   public void queueFeedOnJoin(UUID uuid) {
      upsertFlag(uuid, "feed_on_join", true);
   }

   public void queueAirOnJoin(UUID uuid) {
      upsertFlag(uuid, "air_on_join", true);
   }

   public PendingTeleport loadPendingTeleport(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT pending_world, pending_x, pending_y, pending_z, pending_yaw, pending_pitch "
               + "FROM donut_staff_offline_state WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (!result.next() || result.getString("pending_world") == null) {
               return PendingTeleport.empty();
            }
            return new PendingTeleport(
               result.getString("pending_world"),
               result.getDouble("pending_x"),
               result.getDouble("pending_y"),
               result.getDouble("pending_z"),
               result.getFloat("pending_yaw"),
               result.getFloat("pending_pitch")
            );
         }
      } catch (SQLException exception) {
         return PendingTeleport.empty();
      }
   }

   public void savePendingTeleport(UUID uuid, PendingTeleport teleport) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO donut_staff_offline_state "
               + "(uuid, pending_world, pending_x, pending_y, pending_z, pending_yaw, pending_pitch) "
               + "VALUES (?, ?, ?, ?, ?, ?, ?) "
               + "ON CONFLICT(uuid) DO UPDATE SET "
               + "pending_world = excluded.pending_world, pending_x = excluded.pending_x, "
               + "pending_y = excluded.pending_y, pending_z = excluded.pending_z, "
               + "pending_yaw = excluded.pending_yaw, pending_pitch = excluded.pending_pitch"
         )
      ) {
         statement.setString(1, uuid.toString());
         statement.setString(2, teleport.world());
         statement.setDouble(3, teleport.x());
         statement.setDouble(4, teleport.y());
         statement.setDouble(5, teleport.z());
         statement.setFloat(6, teleport.yaw());
         statement.setFloat(7, teleport.pitch());
         statement.executeUpdate();
      } catch (SQLException exception) {
         if (o0KoOo0o0K.isMySql()) {
            executeMysqlPendingTeleport(uuid, teleport);
         }
      }
   }

   private void executeMysqlPendingTeleport(UUID uuid, PendingTeleport teleport) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO donut_staff_offline_state "
               + "(uuid, pending_world, pending_x, pending_y, pending_z, pending_yaw, pending_pitch) "
               + "VALUES (?, ?, ?, ?, ?, ?, ?) "
               + "ON DUPLICATE KEY UPDATE "
               + "pending_world = VALUES(pending_world), pending_x = VALUES(pending_x), "
               + "pending_y = VALUES(pending_y), pending_z = VALUES(pending_z), "
               + "pending_yaw = VALUES(pending_yaw), pending_pitch = VALUES(pending_pitch)"
         )
      ) {
         statement.setString(1, uuid.toString());
         statement.setString(2, teleport.world());
         statement.setDouble(3, teleport.x());
         statement.setDouble(4, teleport.y());
         statement.setDouble(5, teleport.z());
         statement.setFloat(6, teleport.yaw());
         statement.setFloat(7, teleport.pitch());
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[StaffOffline] Failed to save pending teleport for " + uuid + ": " + exception.getMessage()
         );
      }
   }

   public void clearPendingTeleport(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "UPDATE donut_staff_offline_state SET pending_world = NULL, pending_x = NULL, pending_y = NULL, "
               + "pending_z = NULL, pending_yaw = NULL, pending_pitch = NULL WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         statement.executeUpdate();
      } catch (SQLException ignored) {
      }
   }

   public JoinFlags loadJoinFlags(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT heal_on_join, feed_on_join, air_on_join FROM donut_staff_offline_state WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (!result.next()) {
               return JoinFlags.none();
            }
            return new JoinFlags(
               result.getInt("heal_on_join") == 1,
               result.getInt("feed_on_join") == 1,
               result.getInt("air_on_join") == 1
            );
         }
      } catch (SQLException exception) {
         return JoinFlags.none();
      }
   }

   public void clearJoinFlags(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "UPDATE donut_staff_offline_state SET heal_on_join = 0, feed_on_join = 0, air_on_join = 0 WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         statement.executeUpdate();
      } catch (SQLException ignored) {
      }
   }

   private Optional<Boolean> loadNullableBoolean(UUID uuid, String column) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT " + column + " FROM donut_staff_offline_state WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (!result.next() || result.getObject(column) == null) {
               return Optional.empty();
            }
            return Optional.of(result.getInt(column) == 1);
         }
      } catch (SQLException exception) {
         return Optional.empty();
      }
   }

   private void upsertBoolean(UUID uuid, String column, boolean value) {
      upsertInteger(uuid, column, value ? 1 : 0);
   }

   private void upsertFlag(UUID uuid, String column, boolean value) {
      upsertInteger(uuid, column, value ? 1 : 0);
   }

   private void upsertInteger(UUID uuid, String column, int value) {
      String sql = "INSERT INTO donut_staff_offline_state (uuid, " + column + ") VALUES (?, ?) "
         + "ON CONFLICT(uuid) DO UPDATE SET " + column + " = excluded." + column;
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setInt(2, value);
         statement.executeUpdate();
      } catch (SQLException exception) {
         if (o0KoOo0o0K.isMySql()) {
            executeMysqlUpsertInteger(uuid, column, value);
         }
      }
   }

   private void executeMysqlUpsertInteger(UUID uuid, String column, int value) {
      String sql = "INSERT INTO donut_staff_offline_state (uuid, " + column + ") VALUES (?, ?) "
         + "ON DUPLICATE KEY UPDATE " + column + " = VALUES(" + column + ")";
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setInt(2, value);
         statement.executeUpdate();
      } catch (SQLException ignored) {
      }
   }

   public record PendingTeleport(String world, double x, double y, double z, float yaw, float pitch) {
      public static PendingTeleport empty() {
         return new PendingTeleport(null, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F);
      }

      public boolean isPresent() {
         return world != null && !world.isBlank();
      }
   }

   public record JoinFlags(boolean heal, boolean feed, boolean air) {
      public static JoinFlags none() {
         return new JoinFlags(false, false, false);
      }

      public boolean any() {
         return heal || feed || air;
      }
   }
}
