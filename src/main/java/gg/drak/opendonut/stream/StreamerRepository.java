package gg.drak.opendonut.stream;

import gg.drak.opendonut.DonutSMPCore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import skido.o0KoOo0o0K;

public final class StreamerRepository {
   public StreamerRepository() {
      this.createTable();
   }

   private void createTable() {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "CREATE TABLE IF NOT EXISTS donut_streamers ("
               + "uuid VARCHAR(36) PRIMARY KEY,"
               + "player_name VARCHAR(16) NOT NULL"
               + ")"
         )
      ) {
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().severe("[Stream] Failed to create table: " + exception.getMessage());
      }
   }

   public Map<UUID, String> loadAll() {
      LinkedHashMap<UUID, String> streamers = new LinkedHashMap<>();
      String sql = o0KoOo0o0K.isMySql()
         ? "SELECT uuid, player_name FROM donut_streamers ORDER BY player_name"
         : "SELECT uuid, player_name FROM donut_streamers ORDER BY player_name COLLATE NOCASE";
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql);
         ResultSet result = statement.executeQuery()
      ) {
         while (result.next()) {
            try {
               streamers.put(UUID.fromString(result.getString("uuid")), result.getString("player_name"));
            } catch (IllegalArgumentException ignored) {
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Stream] Failed to load streamers: " + exception.getMessage());
      }
      return streamers;
   }

   public boolean add(UUID uuid, String playerName) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_streamers (uuid, player_name) VALUES (?, ?) ON DUPLICATE KEY UPDATE player_name = VALUES(player_name)"
         : "INSERT INTO donut_streamers (uuid, player_name) VALUES (?, ?) ON CONFLICT(uuid) DO UPDATE SET player_name = excluded.player_name";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setString(2, playerName);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Stream] Failed to add streamer: " + exception.getMessage());
         return false;
      }
   }

   public boolean remove(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement("DELETE FROM donut_streamers WHERE uuid = ?")
      ) {
         statement.setString(1, uuid.toString());
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Stream] Failed to remove streamer: " + exception.getMessage());
         return false;
      }
   }
}
