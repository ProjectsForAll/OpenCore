package gg.drak.opendonut.back;

import gg.drak.opendonut.DonutSMPCore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import skido.o0KoOo0o0K;

/**
 * Stores the last N {@code /back} locations per player, newest first at slot 1.
 * Rows keep the world name rather than a {@link org.bukkit.World}, so a location
 * in an unloaded world stays in the history instead of leaving a hole in it.
 */
public final class BackHistoryRepository {
   public BackHistoryRepository() {
      createTable();
   }

   private void createTable() {
      String sql = "CREATE TABLE IF NOT EXISTS donut_back_history ("
         + "uuid VARCHAR(36) NOT NULL,"
         + "slot INT NOT NULL,"
         + "world VARCHAR(64) NOT NULL,"
         + "x DOUBLE NOT NULL,"
         + "y DOUBLE NOT NULL,"
         + "z DOUBLE NOT NULL,"
         + "yaw FLOAT NOT NULL,"
         + "pitch FLOAT NOT NULL,"
         + "created_at BIGINT NOT NULL,"
         + "PRIMARY KEY (uuid, slot)"
         + ")";
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.executeUpdate();
      } catch (SQLException exception) {
         warn("create table", exception);
      }
   }

   /** Newest first. Never returns more than {@code limit} entries. */
   public List<StoredLocation> load(UUID uuid, int limit) {
      List<StoredLocation> history = new ArrayList<>();
      if (uuid == null || limit <= 0) {
         return history;
      }
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT world, x, y, z, yaw, pitch, created_at FROM donut_back_history "
               + "WHERE uuid = ? ORDER BY slot ASC LIMIT ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         statement.setInt(2, limit);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               history.add(new StoredLocation(
                  result.getString("world"),
                  result.getDouble("x"),
                  result.getDouble("y"),
                  result.getDouble("z"),
                  result.getFloat("yaw"),
                  result.getFloat("pitch"),
                  result.getLong("created_at")
               ));
            }
         }
      } catch (SQLException exception) {
         warn("load history for " + uuid, exception);
      }
      return history;
   }

   /**
    * Replaces the stored history with {@code history} (newest first), trimming
    * anything past the end. Writing the whole list keeps slots contiguous, which
    * a per-row shift would not guarantee if a write failed midway.
    */
   public void replace(UUID uuid, List<StoredLocation> history) {
      if (uuid == null) {
         return;
      }
      try (Connection connection = o0KoOo0o0K.getConnection()) {
         boolean autoCommit = connection.getAutoCommit();
         connection.setAutoCommit(false);
         try {
            try (PreparedStatement delete = connection.prepareStatement(
               "DELETE FROM donut_back_history WHERE uuid = ?"
            )) {
               delete.setString(1, uuid.toString());
               delete.executeUpdate();
            }

            if (!history.isEmpty()) {
               try (PreparedStatement insert = connection.prepareStatement(
                  "INSERT INTO donut_back_history "
                     + "(uuid, slot, world, x, y, z, yaw, pitch, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)"
               )) {
                  int slot = 1;
                  for (StoredLocation location : history) {
                     if (location == null || location.world() == null) {
                        continue;
                     }
                     insert.setString(1, uuid.toString());
                     insert.setInt(2, slot++);
                     insert.setString(3, location.world());
                     insert.setDouble(4, location.x());
                     insert.setDouble(5, location.y());
                     insert.setDouble(6, location.z());
                     insert.setFloat(7, location.yaw());
                     insert.setFloat(8, location.pitch());
                     insert.setLong(9, location.createdAt());
                     insert.addBatch();
                  }
                  insert.executeBatch();
               }
            }
            connection.commit();
         } catch (SQLException exception) {
            connection.rollback();
            throw exception;
         } finally {
            connection.setAutoCommit(autoCommit);
         }
      } catch (SQLException exception) {
         warn("save history for " + uuid, exception);
      }
   }

   public void clear(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "DELETE FROM donut_back_history WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         statement.executeUpdate();
      } catch (SQLException exception) {
         warn("clear history for " + uuid, exception);
      }
   }

   private static void warn(String action, SQLException exception) {
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      if (plugin != null) {
         plugin.getLogger().warning("[BackHistory] Failed to " + action + ": " + exception.getMessage());
      }
   }
}
