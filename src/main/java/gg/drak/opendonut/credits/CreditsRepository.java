package gg.drak.opendonut.credits;

import gg.drak.opendonut.DonutSMPCore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;
import skido.o0KoOo0o0K;

public final class CreditsRepository {
   public CreditsRepository() {
      this.createTable();
   }

   private void createTable() {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "CREATE TABLE IF NOT EXISTS donut_credits ("
               + "uuid VARCHAR(36) PRIMARY KEY,"
               + "balance BIGINT NOT NULL DEFAULT 0,"
               + "player_name VARCHAR(16)"
               + ")"
         )
      ) {
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().severe("[Credits] Failed to create table: " + exception.getMessage());
      }
   }

   public long loadBalance(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement("SELECT balance FROM donut_credits WHERE uuid = ?")
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               return result.getLong("balance");
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Credits] Failed to load balance: " + exception.getMessage());
      }
      return 0L;
   }

   public UUID findUuidByName(String playerName) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT uuid FROM donut_credits WHERE LOWER(player_name) = LOWER(?) LIMIT 1"
         )
      ) {
         statement.setString(1, playerName);
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               return UUID.fromString(result.getString("uuid"));
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Credits] Failed to lookup player: " + exception.getMessage());
      }
      return null;
   }

   public boolean setBalance(UUID uuid, String playerName, long balance) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_credits (uuid, balance, player_name) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE balance = VALUES(balance), player_name = VALUES(player_name)"
         : "INSERT INTO donut_credits (uuid, balance, player_name) VALUES (?, ?, ?) ON CONFLICT(uuid) DO UPDATE SET balance = excluded.balance, player_name = excluded.player_name";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setLong(2, balance);
         statement.setString(3, playerName);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Credits] Failed to set balance: " + exception.getMessage());
         return false;
      }
   }

   public boolean atomicAdd(UUID uuid, String playerName, long delta) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_credits (uuid, balance, player_name) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE balance = balance + VALUES(balance), player_name = VALUES(player_name)"
         : "INSERT INTO donut_credits (uuid, balance, player_name) VALUES (?, ?, ?) ON CONFLICT(uuid) DO UPDATE SET balance = balance + excluded.balance, player_name = excluded.player_name";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setLong(2, delta);
         statement.setString(3, playerName);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Credits] Failed to add balance: " + exception.getMessage());
         return false;
      }
   }

   public boolean atomicTransfer(UUID from, UUID to, String fromName, String toName, long amount) {
      if (amount <= 0L) {
         return false;
      }

      try (
         Connection connection = o0KoOo0o0K.getConnection()
      ) {
         connection.setAutoCommit(false);
         try {
            long fromBalance = this.loadBalanceForUpdate(connection, from);
            if (fromBalance < amount) {
               connection.rollback();
               return false;
            }

            this.upsertBalance(connection, from, fromName, fromBalance - amount);
            long toBalance = this.loadBalanceForUpdate(connection, to);
            this.upsertBalance(connection, to, toName, toBalance + amount);
            connection.commit();
            return true;
         } catch (SQLException exception) {
            connection.rollback();
            DonutSMPCore.getInstance().getLogger().warning("[Credits] Transfer failed: " + exception.getMessage());
            return false;
         } finally {
            connection.setAutoCommit(true);
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Credits] Transfer connection failed: " + exception.getMessage());
         return false;
      }
   }

   private long loadBalanceForUpdate(Connection connection, UUID uuid) throws SQLException {
      try (PreparedStatement statement = connection.prepareStatement("SELECT balance FROM donut_credits WHERE uuid = ?")) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               return result.getLong("balance");
            }
         }
      }
      return 0L;
   }

   private void upsertBalance(Connection connection, UUID uuid, String playerName, long balance) throws SQLException {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_credits (uuid, balance, player_name) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE balance = VALUES(balance), player_name = VALUES(player_name)"
         : "INSERT INTO donut_credits (uuid, balance, player_name) VALUES (?, ?, ?) ON CONFLICT(uuid) DO UPDATE SET balance = excluded.balance, player_name = excluded.player_name";

      try (PreparedStatement statement = connection.prepareStatement(sql)) {
         statement.setString(1, uuid.toString());
         statement.setLong(2, balance);
         statement.setString(3, playerName);
         statement.executeUpdate();
      }
   }
}
