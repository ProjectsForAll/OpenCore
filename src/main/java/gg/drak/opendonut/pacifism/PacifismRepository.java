package gg.drak.opendonut.pacifism;

import gg.drak.opendonut.DonutSMPCore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;
import skido.o0KoOo0o0K;

public final class PacifismRepository {
   public record PacifismRow(boolean pvpEnabled, long lastToggleMillis) {
   }

   public PacifismRepository() {
      this.createTable();
   }

   private void createTable() {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "CREATE TABLE IF NOT EXISTS donut_pacifism ("
               + "uuid VARCHAR(36) PRIMARY KEY,"
               + "pvp_enabled TINYINT NOT NULL DEFAULT 1,"
               + "last_toggle_millis BIGINT NOT NULL DEFAULT 0,"
               + "player_name VARCHAR(16)"
               + ")"
         )
      ) {
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().severe("[Pacifism] Failed to create table: " + exception.getMessage());
      }
   }

   public Optional<PacifismRow> load(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT pvp_enabled, last_toggle_millis FROM donut_pacifism WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               return Optional.of(new PacifismRow(
                  result.getInt("pvp_enabled") != 0,
                  result.getLong("last_toggle_millis")
               ));
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Pacifism] Failed to load: " + exception.getMessage());
      }
      return Optional.empty();
   }

   public boolean save(UUID uuid, String playerName, boolean pvpEnabled, long lastToggleMillis) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_pacifism (uuid, pvp_enabled, last_toggle_millis, player_name) VALUES (?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE pvp_enabled = VALUES(pvp_enabled), "
            + "last_toggle_millis = VALUES(last_toggle_millis), player_name = VALUES(player_name)"
         : "INSERT INTO donut_pacifism (uuid, pvp_enabled, last_toggle_millis, player_name) VALUES (?, ?, ?, ?) "
            + "ON CONFLICT(uuid) DO UPDATE SET pvp_enabled = excluded.pvp_enabled, "
            + "last_toggle_millis = excluded.last_toggle_millis, player_name = excluded.player_name";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setInt(2, pvpEnabled ? 1 : 0);
         statement.setLong(3, lastToggleMillis);
         statement.setString(4, playerName);
         statement.executeUpdate();
         return true;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Pacifism] Failed to save: " + exception.getMessage());
         return false;
      }
   }
}
