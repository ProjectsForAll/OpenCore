package gg.drak.opendonut.afk;

import gg.drak.opendonut.DonutSMPCore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;
import skido.o0KoOo0o0K;

public final class AfkRepository {
   public AfkRepository() {
      this.createTable();
   }

   private void createTable() {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "CREATE TABLE IF NOT EXISTS donut_afk ("
               + "uuid VARCHAR(36) PRIMARY KEY,"
               + "afk_time_ms BIGINT NOT NULL DEFAULT 0,"
               + "player_name VARCHAR(16)"
               + ")"
         )
      ) {
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().severe("[AFK] Failed to create table: " + exception.getMessage());
      }
   }

   public long loadAfkTimeMs(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT afk_time_ms FROM donut_afk WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               return Math.max(0L, result.getLong("afk_time_ms"));
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[AFK] Failed to load: " + exception.getMessage());
      }
      return 0L;
   }

   public boolean saveAfkTimeMs(UUID uuid, String playerName, long afkTimeMs) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_afk (uuid, afk_time_ms, player_name) VALUES (?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE afk_time_ms = VALUES(afk_time_ms), player_name = VALUES(player_name)"
         : "INSERT INTO donut_afk (uuid, afk_time_ms, player_name) VALUES (?, ?, ?) "
            + "ON CONFLICT(uuid) DO UPDATE SET afk_time_ms = excluded.afk_time_ms, player_name = excluded.player_name";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setLong(2, Math.max(0L, afkTimeMs));
         statement.setString(3, playerName);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[AFK] Failed to save: " + exception.getMessage());
         return false;
      }
   }
}
