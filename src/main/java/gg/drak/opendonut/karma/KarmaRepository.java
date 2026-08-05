package gg.drak.opendonut.karma;

import gg.drak.opendonut.DonutSMPCore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;
import skido.o0KoOo0o0K;

public final class KarmaRepository {
   public record KarmaRow(long karma, boolean autoWb, boolean autoGg) {
   }

   public KarmaRepository() {
      this.createTable();
   }

   private void createTable() {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "CREATE TABLE IF NOT EXISTS donut_karma ("
               + "uuid VARCHAR(36) PRIMARY KEY,"
               + "karma BIGINT NOT NULL DEFAULT 0,"
               + "auto_wb TINYINT NOT NULL DEFAULT 1,"
               + "auto_gg TINYINT NOT NULL DEFAULT 1,"
               + "player_name VARCHAR(16)"
               + ")"
         )
      ) {
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().severe("[Karma] Failed to create table: " + exception.getMessage());
      }
   }

   public KarmaRow load(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT karma, auto_wb, auto_gg FROM donut_karma WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               return new KarmaRow(
                  result.getLong("karma"),
                  result.getInt("auto_wb") != 0,
                  result.getInt("auto_gg") != 0
               );
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Karma] Failed to load: " + exception.getMessage());
      }
      return new KarmaRow(0L, true, true);
   }

   public boolean ensureRow(UUID uuid, String playerName) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_karma (uuid, karma, auto_wb, auto_gg, player_name) VALUES (?, 0, 1, 1, ?) "
            + "ON DUPLICATE KEY UPDATE player_name = VALUES(player_name)"
         : "INSERT INTO donut_karma (uuid, karma, auto_wb, auto_gg, player_name) VALUES (?, 0, 1, 1, ?) "
            + "ON CONFLICT(uuid) DO UPDATE SET player_name = excluded.player_name";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setString(2, playerName);
         statement.executeUpdate();
         return true;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Karma] Failed to ensure row: " + exception.getMessage());
         return false;
      }
   }

   public boolean setKarma(UUID uuid, String playerName, long karma) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_karma (uuid, karma, auto_wb, auto_gg, player_name) VALUES (?, ?, 1, 1, ?) "
            + "ON DUPLICATE KEY UPDATE karma = VALUES(karma), player_name = VALUES(player_name)"
         : "INSERT INTO donut_karma (uuid, karma, auto_wb, auto_gg, player_name) VALUES (?, ?, 1, 1, ?) "
            + "ON CONFLICT(uuid) DO UPDATE SET karma = excluded.karma, player_name = excluded.player_name";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setLong(2, Math.max(0L, karma));
         statement.setString(3, playerName);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Karma] Failed to set karma: " + exception.getMessage());
         return false;
      }
   }

   public boolean addKarma(UUID uuid, String playerName, long amount) {
      if (amount == 0L) {
         return true;
      }
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_karma (uuid, karma, auto_wb, auto_gg, player_name) VALUES (?, ?, 1, 1, ?) "
            + "ON DUPLICATE KEY UPDATE karma = karma + VALUES(karma), player_name = VALUES(player_name)"
         : "INSERT INTO donut_karma (uuid, karma, auto_wb, auto_gg, player_name) VALUES (?, ?, 1, 1, ?) "
            + "ON CONFLICT(uuid) DO UPDATE SET karma = karma + excluded.karma, player_name = excluded.player_name";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setLong(2, amount);
         statement.setString(3, playerName);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Karma] Failed to add karma: " + exception.getMessage());
         return false;
      }
   }

   public boolean setAutoWb(UUID uuid, String playerName, boolean enabled) {
      return this.setAutoFlag(uuid, playerName, "auto_wb", enabled);
   }

   public boolean setAutoGg(UUID uuid, String playerName, boolean enabled) {
      return this.setAutoFlag(uuid, playerName, "auto_gg", enabled);
   }

   private boolean setAutoFlag(UUID uuid, String playerName, String column, boolean enabled) {
      if (!"auto_wb".equals(column) && !"auto_gg".equals(column)) {
         return false;
      }

      // Single upsert — avoid ensureRow + UPDATE (two pool borrows) under SQLite contention.
      String sql;
      if (o0KoOo0o0K.isMySql()) {
         sql = "INSERT INTO donut_karma (uuid, karma, auto_wb, auto_gg, player_name) VALUES (?, 0, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE " + column + " = VALUES(" + column + "), player_name = VALUES(player_name)";
      } else {
         sql = "INSERT INTO donut_karma (uuid, karma, auto_wb, auto_gg, player_name) VALUES (?, 0, ?, ?, ?) "
            + "ON CONFLICT(uuid) DO UPDATE SET " + column + " = excluded." + column
            + ", player_name = excluded.player_name";
      }

      boolean autoWb = "auto_wb".equals(column) ? enabled : true;
      boolean autoGg = "auto_gg".equals(column) ? enabled : true;
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setInt(2, autoWb ? 1 : 0);
         statement.setInt(3, autoGg ? 1 : 0);
         statement.setString(4, playerName);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Karma] Failed to set " + column + ": " + exception.getMessage());
         return false;
      }
   }
}
