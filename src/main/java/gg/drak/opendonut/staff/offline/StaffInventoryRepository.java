package gg.drak.opendonut.staff.offline;

import gg.drak.opendonut.DonutSMPCore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.inventory.ItemStack;
import skido.o0KoOo0o0K;

public final class StaffInventoryRepository {
   public StaffInventoryRepository() {
      createTable();
   }

   private void createTable() {
      String sql = o0KoOo0o0K.isMySql()
         ? "CREATE TABLE IF NOT EXISTS donut_staff_inventory_cache ("
            + "uuid VARCHAR(36) PRIMARY KEY,"
            + "player_name VARCHAR(16) NOT NULL,"
            + "inventory MEDIUMTEXT NOT NULL,"
            + "armor MEDIUMTEXT NOT NULL,"
            + "offhand MEDIUMTEXT,"
            + "synced_at BIGINT NOT NULL,"
            + "pending_offline_edit TINYINT NOT NULL DEFAULT 0"
            + ")"
         : "CREATE TABLE IF NOT EXISTS donut_staff_inventory_cache ("
            + "uuid VARCHAR(36) PRIMARY KEY,"
            + "player_name TEXT NOT NULL,"
            + "inventory TEXT NOT NULL,"
            + "armor TEXT NOT NULL,"
            + "offhand TEXT,"
            + "synced_at INTEGER NOT NULL,"
            + "pending_offline_edit INTEGER NOT NULL DEFAULT 0"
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
            "[StaffInventory] Failed to create cache table: " + exception.getMessage()
         );
      }
   }

   public Optional<CachedInventory> load(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT player_name, inventory, armor, offhand, synced_at, pending_offline_edit "
               + "FROM donut_staff_inventory_cache WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (!result.next()) {
               return Optional.empty();
            }
            return Optional.of(new CachedInventory(
               result.getString("player_name"),
               StaffInventoryCodec.deserializeItems(result.getString("inventory"), 36),
               StaffInventoryCodec.deserializeItems(result.getString("armor"), 4),
               StaffInventoryCodec.deserializeItem(result.getString("offhand")),
               result.getLong("synced_at"),
               result.getInt("pending_offline_edit") == 1
            ));
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[StaffInventory] Failed to load cache for " + uuid + ": " + exception.getMessage()
         );
         return Optional.empty();
      }
   }

   public void saveSnapshot(UUID uuid, String playerName, OfflinePlayerDataService.OfflineInventoryData inventory) {
      saveSnapshot(uuid, playerName, inventory, System.currentTimeMillis());
   }

   public void saveSnapshot(
      UUID uuid,
      String playerName,
      OfflinePlayerDataService.OfflineInventoryData inventory,
      long syncedAt
   ) {
      save(uuid, playerName, inventory, false, syncedAt);
   }

   public void saveOfflineEdit(UUID uuid, String playerName, OfflinePlayerDataService.OfflineInventoryData inventory) {
      saveOfflineEdit(uuid, playerName, inventory, System.currentTimeMillis());
   }

   public void saveOfflineEdit(
      UUID uuid,
      String playerName,
      OfflinePlayerDataService.OfflineInventoryData inventory,
      long syncedAt
   ) {
      save(uuid, playerName, inventory, true, syncedAt);
   }

   /**
    * Replaces a pending edit with the inventory that was actually applied to the
    * player, and clears the pending flag in the same database operation.
    */
   public boolean saveAppliedOfflineEdit(
      UUID uuid,
      String playerName,
      OfflinePlayerDataService.OfflineInventoryData inventory,
      long expectedEditAt,
      long syncedAt
   ) {
      String sql =
         "UPDATE donut_staff_inventory_cache SET player_name = ?, inventory = ?, armor = ?, offhand = ?, "
            + "synced_at = ?, pending_offline_edit = 0 "
            + "WHERE uuid = ? AND pending_offline_edit = 1 AND synced_at = ?";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, playerName == null || playerName.isBlank() ? uuid.toString() : playerName);
         statement.setString(2, StaffInventoryCodec.serializeItems(inventory.contents()));
         statement.setString(3, StaffInventoryCodec.serializeItems(inventory.armor()));
         statement.setString(4, StaffInventoryCodec.serializeItem(inventory.offHand()));
         statement.setLong(5, syncedAt);
         statement.setString(6, uuid.toString());
         statement.setLong(7, expectedEditAt);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[StaffInventory] Failed to apply cache for " + uuid + ": " + exception.getMessage()
         );
         return false;
      }
   }

   private void save(
      UUID uuid,
      String playerName,
      OfflinePlayerDataService.OfflineInventoryData inventory,
      boolean pendingOfflineEdit,
      long syncedAt
   ) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_staff_inventory_cache "
            + "(uuid, player_name, inventory, armor, offhand, synced_at, pending_offline_edit) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE "
            + "player_name=IF(VALUES(synced_at) >= synced_at "
            + "AND (VALUES(pending_offline_edit) = 1 OR pending_offline_edit = 0), VALUES(player_name), player_name), "
            + "inventory=IF(VALUES(synced_at) >= synced_at "
            + "AND (VALUES(pending_offline_edit) = 1 OR pending_offline_edit = 0), VALUES(inventory), inventory), "
            + "armor=IF(VALUES(synced_at) >= synced_at "
            + "AND (VALUES(pending_offline_edit) = 1 OR pending_offline_edit = 0), VALUES(armor), armor), "
            + "offhand=IF(VALUES(synced_at) >= synced_at "
            + "AND (VALUES(pending_offline_edit) = 1 OR pending_offline_edit = 0), VALUES(offhand), offhand), "
            + "synced_at=IF(VALUES(synced_at) >= synced_at "
            + "AND (VALUES(pending_offline_edit) = 1 OR pending_offline_edit = 0), VALUES(synced_at), synced_at), "
            + "pending_offline_edit=IF(VALUES(synced_at) >= synced_at "
            + "AND (VALUES(pending_offline_edit) = 1 OR pending_offline_edit = 0), "
            + "VALUES(pending_offline_edit), pending_offline_edit)"
         : "INSERT INTO donut_staff_inventory_cache "
            + "(uuid, player_name, inventory, armor, offhand, synced_at, pending_offline_edit) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?) "
            + "ON CONFLICT(uuid) DO UPDATE SET "
            + "player_name=excluded.player_name, inventory=excluded.inventory, armor=excluded.armor, "
            + "offhand=excluded.offhand, synced_at=excluded.synced_at, "
            + "pending_offline_edit=excluded.pending_offline_edit "
            + "WHERE excluded.synced_at >= donut_staff_inventory_cache.synced_at "
            + "AND (excluded.pending_offline_edit = 1 OR donut_staff_inventory_cache.pending_offline_edit = 0)";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setString(2, playerName == null || playerName.isBlank() ? uuid.toString() : playerName);
         statement.setString(3, StaffInventoryCodec.serializeItems(inventory.contents()));
         statement.setString(4, StaffInventoryCodec.serializeItems(inventory.armor()));
         statement.setString(5, StaffInventoryCodec.serializeItem(inventory.offHand()));
         statement.setLong(6, syncedAt);
         statement.setInt(7, pendingOfflineEdit ? 1 : 0);
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[StaffInventory] Failed to save cache for " + uuid + ": " + exception.getMessage()
         );
      }
   }

   public void clearPendingOfflineEdit(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "UPDATE donut_staff_inventory_cache SET pending_offline_edit = 0 WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         statement.executeUpdate();
      } catch (SQLException ignored) {
      }
   }

   public record CachedInventory(
      String playerName,
      ItemStack[] contents,
      ItemStack[] armor,
      ItemStack offHand,
      long syncedAt,
      boolean pendingOfflineEdit
   ) {
      public OfflinePlayerDataService.OfflineInventoryData toOfflineData() {
         return new OfflinePlayerDataService.OfflineInventoryData(contents, armor, offHand);
      }
   }
}
