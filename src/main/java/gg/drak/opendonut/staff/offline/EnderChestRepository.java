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

/**
 * Database copy of player ender chests, mirroring
 * {@link StaffInventoryRepository} so offline viewing and editing behave the
 * same way for both inventories.
 *
 * <p>Rows always hold {@link EnderChestSyncService#MAX_SIZE} slots regardless of
 * whether the expanded ender chest is currently enabled. The expanded feature is
 * toggleable at runtime, and truncating to the vanilla 27 would destroy slots
 * 27-53 the moment it was turned off.
 */
public final class EnderChestRepository {
   public EnderChestRepository() {
      createTable();
   }

   private void createTable() {
      String sql = o0KoOo0o0K.isMySql()
         ? "CREATE TABLE IF NOT EXISTS donut_staff_enderchest_cache ("
            + "uuid VARCHAR(36) PRIMARY KEY,"
            + "player_name VARCHAR(16) NOT NULL,"
            + "contents MEDIUMTEXT NOT NULL,"
            + "size INT NOT NULL,"
            + "synced_at BIGINT NOT NULL,"
            + "pending_offline_edit TINYINT NOT NULL DEFAULT 0"
            + ")"
         : "CREATE TABLE IF NOT EXISTS donut_staff_enderchest_cache ("
            + "uuid VARCHAR(36) PRIMARY KEY,"
            + "player_name TEXT NOT NULL,"
            + "contents TEXT NOT NULL,"
            + "size INTEGER NOT NULL,"
            + "synced_at INTEGER NOT NULL,"
            + "pending_offline_edit INTEGER NOT NULL DEFAULT 0"
            + ")";
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.executeUpdate();
      } catch (SQLException exception) {
         warn("create cache table", exception);
      }
   }

   public Optional<CachedEnderChest> load(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT player_name, contents, size, synced_at, pending_offline_edit "
               + "FROM donut_staff_enderchest_cache WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (!result.next()) {
               return Optional.empty();
            }
            int size = Math.max(result.getInt("size"), EnderChestSyncService.MAX_SIZE);
            return Optional.of(new CachedEnderChest(
               result.getString("player_name"),
               StaffInventoryCodec.deserializeItems(result.getString("contents"), size),
               result.getLong("synced_at"),
               result.getInt("pending_offline_edit") == 1
            ));
         }
      } catch (SQLException exception) {
         warn("load cache for " + uuid, exception);
         return Optional.empty();
      }
   }

   public void saveSnapshot(UUID uuid, String playerName, ItemStack[] contents, long syncedAt) {
      save(uuid, playerName, contents, false, syncedAt);
   }

   public void saveOfflineEdit(UUID uuid, String playerName, ItemStack[] contents, long syncedAt) {
      save(uuid, playerName, contents, true, syncedAt);
   }

   /**
    * Replaces a pending edit with the contents actually applied to the player and
    * clears the pending flag in the same statement, so a concurrent write cannot
    * drop the edit between the apply and the clear.
    */
   public boolean saveAppliedOfflineEdit(
      UUID uuid,
      String playerName,
      ItemStack[] contents,
      long expectedEditAt,
      long syncedAt
   ) {
      String sql = "UPDATE donut_staff_enderchest_cache SET player_name = ?, contents = ?, size = ?, "
         + "synced_at = ?, pending_offline_edit = 0 "
         + "WHERE uuid = ? AND pending_offline_edit = 1 AND synced_at = ?";
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, safeName(uuid, playerName));
         statement.setString(2, StaffInventoryCodec.serializeItems(contents));
         statement.setInt(3, EnderChestSyncService.MAX_SIZE);
         statement.setLong(4, syncedAt);
         statement.setString(5, uuid.toString());
         statement.setLong(6, expectedEditAt);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         warn("apply cache for " + uuid, exception);
         return false;
      }
   }

   private void save(UUID uuid, String playerName, ItemStack[] contents, boolean pendingOfflineEdit, long syncedAt) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_staff_enderchest_cache "
            + "(uuid, player_name, contents, size, synced_at, pending_offline_edit) "
            + "VALUES (?, ?, ?, ?, ?, ?) "
            + "ON DUPLICATE KEY UPDATE "
            + "player_name=IF(VALUES(synced_at) >= synced_at "
            + "AND (VALUES(pending_offline_edit) = 1 OR pending_offline_edit = 0), VALUES(player_name), player_name), "
            + "contents=IF(VALUES(synced_at) >= synced_at "
            + "AND (VALUES(pending_offline_edit) = 1 OR pending_offline_edit = 0), VALUES(contents), contents), "
            + "size=IF(VALUES(synced_at) >= synced_at "
            + "AND (VALUES(pending_offline_edit) = 1 OR pending_offline_edit = 0), VALUES(size), size), "
            + "synced_at=IF(VALUES(synced_at) >= synced_at "
            + "AND (VALUES(pending_offline_edit) = 1 OR pending_offline_edit = 0), VALUES(synced_at), synced_at), "
            + "pending_offline_edit=IF(VALUES(synced_at) >= synced_at "
            + "AND (VALUES(pending_offline_edit) = 1 OR pending_offline_edit = 0), "
            + "VALUES(pending_offline_edit), pending_offline_edit)"
         : "INSERT INTO donut_staff_enderchest_cache "
            + "(uuid, player_name, contents, size, synced_at, pending_offline_edit) "
            + "VALUES (?, ?, ?, ?, ?, ?) "
            + "ON CONFLICT(uuid) DO UPDATE SET "
            + "player_name=excluded.player_name, contents=excluded.contents, size=excluded.size, "
            + "synced_at=excluded.synced_at, pending_offline_edit=excluded.pending_offline_edit "
            + "WHERE excluded.synced_at >= donut_staff_enderchest_cache.synced_at "
            + "AND (excluded.pending_offline_edit = 1 OR donut_staff_enderchest_cache.pending_offline_edit = 0)";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setString(2, safeName(uuid, playerName));
         statement.setString(3, StaffInventoryCodec.serializeItems(contents));
         statement.setInt(4, EnderChestSyncService.MAX_SIZE);
         statement.setLong(5, syncedAt);
         statement.setInt(6, pendingOfflineEdit ? 1 : 0);
         statement.executeUpdate();
      } catch (SQLException exception) {
         warn("save cache for " + uuid, exception);
      }
   }

   private static String safeName(UUID uuid, String playerName) {
      return playerName == null || playerName.isBlank() ? uuid.toString() : playerName;
   }

   private static void warn(String action, SQLException exception) {
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      if (plugin != null) {
         plugin.getLogger().warning("[EnderChest] Failed to " + action + ": " + exception.getMessage());
      }
   }

   public record CachedEnderChest(
      String playerName,
      ItemStack[] contents,
      long syncedAt,
      boolean pendingOfflineEdit
   ) {
   }
}
