package gg.drak.opendonut.display;

import gg.drak.opendonut.DonutSMPCore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import skido.o0KoOo0o0K;

public final class NickRepository {
   public NickRepository() {
      this.createTable();
   }

   private void createTable() {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "CREATE TABLE IF NOT EXISTS donut_player_nicks ("
               + "uuid VARCHAR(36) PRIMARY KEY,"
               + "nickname TEXT NOT NULL"
               + ")"
         )
      ) {
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().severe("[Nick] Failed to create table: " + exception.getMessage());
      }
   }

   public String loadNickname(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement("SELECT nickname FROM donut_player_nicks WHERE uuid = ?")
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               return result.getString("nickname");
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Nick] Failed to load nickname: " + exception.getMessage());
      }
      return null;
   }

   public Map<UUID, String> loadAllNicknames() {
      ConcurrentHashMap<UUID, String> nicknames = new ConcurrentHashMap<>();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement("SELECT uuid, nickname FROM donut_player_nicks");
         ResultSet result = statement.executeQuery()
      ) {
         while (result.next()) {
            nicknames.put(UUID.fromString(result.getString("uuid")), result.getString("nickname"));
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Nick] Failed to load nicknames: " + exception.getMessage());
      }
      return nicknames;
   }

   public boolean saveNickname(UUID uuid, String nickname) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_player_nicks (uuid, nickname) VALUES (?, ?) ON DUPLICATE KEY UPDATE nickname = VALUES(nickname)"
         : "INSERT INTO donut_player_nicks (uuid, nickname) VALUES (?, ?) ON CONFLICT(uuid) DO UPDATE SET nickname = excluded.nickname";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setString(2, nickname);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Nick] Failed to save nickname: " + exception.getMessage());
         return false;
      }
   }

   public boolean deleteNickname(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement("DELETE FROM donut_player_nicks WHERE uuid = ?")
      ) {
         statement.setString(1, uuid.toString());
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Nick] Failed to delete nickname: " + exception.getMessage());
         return false;
      }
   }
}
