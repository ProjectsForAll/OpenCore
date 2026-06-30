package gg.drak.opendonut.inventorybackup;

import gg.drak.opendonut.DonutSMPCore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import skido.o0KoOo0o0K;

public final class InventoryBackupRepository {
   public InventoryBackupRepository() {
      createTable();
   }

   private void createTable() {
      String sql = o0KoOo0o0K.isMySql()
         ? "CREATE TABLE IF NOT EXISTS donut_inventory_snapshots ("
            + "id BIGINT AUTO_INCREMENT PRIMARY KEY,"
            + "uuid VARCHAR(36) NOT NULL,"
            + "world VARCHAR(64) NOT NULL,"
            + "trigger_type VARCHAR(32) NOT NULL,"
            + "inventory_data TEXT NOT NULL,"
            + "total_experience INT NOT NULL DEFAULT 0,"
            + "level INT NOT NULL DEFAULT 0,"
            + "item_count INT NOT NULL DEFAULT 0,"
            + "created_at BIGINT NOT NULL,"
            + "INDEX idx_inv_snapshots_uuid_created (uuid, created_at DESC)"
            + ")"
         : "CREATE TABLE IF NOT EXISTS donut_inventory_snapshots ("
            + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
            + "uuid VARCHAR(36) NOT NULL,"
            + "world VARCHAR(64) NOT NULL,"
            + "trigger_type VARCHAR(32) NOT NULL,"
            + "inventory_data TEXT NOT NULL,"
            + "total_experience INTEGER NOT NULL DEFAULT 0,"
            + "level INTEGER NOT NULL DEFAULT 0,"
            + "item_count INTEGER NOT NULL DEFAULT 0,"
            + "created_at INTEGER NOT NULL"
            + ")";

      execute(sql);

      if (!o0KoOo0o0K.isMySql()) {
         execute(
            "CREATE INDEX IF NOT EXISTS idx_inv_snapshots_uuid_created "
               + "ON donut_inventory_snapshots (uuid, created_at DESC)"
         );
      }
   }

   private void execute(String sql) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().severe(
            "[InventoryBackup] Failed to create table: " + exception.getMessage()
         );
      }
   }

   public void save(UUID uuid, String world, SaveTrigger trigger, InventorySnapshot snapshot) {
      saveAndTrim(uuid, world, trigger, snapshot, Integer.MAX_VALUE, false);
   }

   public void saveAndTrim(
      UUID uuid,
      String world,
      SaveTrigger trigger,
      InventorySnapshot snapshot,
      int maxSnapshots,
      boolean trim
   ) {
      if (snapshot == null) {
         return;
      }

      String encoded;
      try {
         encoded = snapshot.serialize();
      } catch (Exception exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[InventoryBackup] Failed to serialize inventory for " + uuid + ": " + exception.getMessage()
         );
         return;
      }

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO donut_inventory_snapshots "
               + "(uuid, world, trigger_type, inventory_data, total_experience, level, item_count, created_at) "
               + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
            Statement.RETURN_GENERATED_KEYS
         )
      ) {
         statement.setString(1, uuid.toString());
         statement.setString(2, world);
         statement.setString(3, trigger.name());
         statement.setString(4, encoded);
         statement.setInt(5, snapshot.totalExperience());
         statement.setInt(6, snapshot.level());
         statement.setInt(7, snapshot.itemCount());
         statement.setLong(8, System.currentTimeMillis());
         statement.executeUpdate();

         if (trim) {
            trimOldSnapshots(connection, uuid, maxSnapshots);
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[InventoryBackup] Failed to save snapshot for " + uuid + ": " + exception.getMessage()
         );
      }
   }

   public void trimOldSnapshots(UUID uuid, int maxSnapshots) {
      if (maxSnapshots <= 0) {
         return;
      }

      try (Connection connection = o0KoOo0o0K.getConnection()) {
         trimOldSnapshots(connection, uuid, maxSnapshots);
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[InventoryBackup] Failed to trim snapshots for " + uuid + ": " + exception.getMessage()
         );
      }
   }

   private void trimOldSnapshots(Connection connection, UUID uuid, int maxSnapshots) throws SQLException {
      if (maxSnapshots <= 0) {
         return;
      }

      String sql = o0KoOo0o0K.isMySql()
         ? "DELETE FROM donut_inventory_snapshots WHERE uuid = ? AND id NOT IN ("
            + "SELECT id FROM (SELECT id FROM donut_inventory_snapshots WHERE uuid = ? "
            + "ORDER BY created_at DESC LIMIT ?) AS recent)"
         : "DELETE FROM donut_inventory_snapshots WHERE uuid = ? AND id NOT IN ("
            + "SELECT id FROM donut_inventory_snapshots WHERE uuid = ? "
            + "ORDER BY created_at DESC LIMIT ?)";

      try (PreparedStatement statement = connection.prepareStatement(sql)) {
         statement.setString(1, uuid.toString());
         statement.setString(2, uuid.toString());
         statement.setInt(3, maxSnapshots);
         statement.executeUpdate();
      }
   }

   public List<SnapshotSummary> listSummaries(UUID uuid, int limit) {
      ArrayList<SnapshotSummary> summaries = new ArrayList<>();

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT id, world, trigger_type, created_at, total_experience, level, item_count "
               + "FROM donut_inventory_snapshots WHERE uuid = ? ORDER BY created_at DESC LIMIT ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         statement.setInt(2, limit);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               SaveTrigger trigger;
               try {
                  trigger = SaveTrigger.valueOf(result.getString("trigger_type"));
               } catch (IllegalArgumentException exception) {
                  trigger = SaveTrigger.JOIN;
               }
               summaries.add(new SnapshotSummary(
                  result.getLong("id"),
                  result.getString("world"),
                  trigger,
                  result.getLong("created_at"),
                  result.getInt("total_experience"),
                  result.getInt("level"),
                  result.getInt("item_count")
               ));
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[InventoryBackup] Failed to list snapshots for " + uuid + ": " + exception.getMessage()
         );
      }

      return summaries;
   }

   public Optional<InventorySnapshot> loadSnapshot(long snapshotId) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT inventory_data FROM donut_inventory_snapshots WHERE id = ?"
         )
      ) {
         statement.setLong(1, snapshotId);
         try (ResultSet result = statement.executeQuery()) {
            if (!result.next()) {
               return Optional.empty();
            }
            return Optional.ofNullable(InventorySnapshot.deserialize(result.getString("inventory_data")));
         }
      } catch (Exception exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[InventoryBackup] Failed to load snapshot " + snapshotId + ": " + exception.getMessage()
         );
         return Optional.empty();
      }
   }
}
