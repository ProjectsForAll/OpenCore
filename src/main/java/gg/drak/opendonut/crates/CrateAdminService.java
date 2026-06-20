package gg.drak.opendonut.crates;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.crossserver.CrossServerPlayerTracker;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import skido.KoOKo0o0K;
import skido.KoOo0KKoOK;
import skido.o0KoOo0o0K;
import skido.oOo0o0o0o0K;

public final class CrateAdminService {
   private CrateAdminService() {
   }

   public static boolean removeCrate(String typeId) {
      oOo0o0o0o0K type = requireConfiguredRuntimeType(typeId);
      if (type == null) {
         return false;
      }
      KoOKo0o0K.getInstance().removeCrate(type);
      return true;
   }

   public static int resetKeysForAllPlayers(Collection<String> typeIds) {
      List<oOo0o0o0o0K> types = resolveTypes(typeIds);
      if (types.isEmpty()) {
         return 0;
      }

      int affectedPlayers = 0;
      Set<UUID> touched = new HashSet<>();

      for (OfflinePlayer offlinePlayer : Bukkit.getOfflinePlayers()) {
         UUID uuid = offlinePlayer.getUniqueId();
         if (uuid == null) {
            continue;
         }

         boolean changed = false;
         for (oOo0o0o0o0K type : types) {
            if (offlinePlayer.isOnline()) {
               Player online = offlinePlayer.getPlayer();
               if (online != null && KoOo0KKoOK.getInstance().getKeys(online, type) > 0) {
                  KoOo0KKoOK.getInstance().setKeys(online, type, 0);
                  changed = true;
               }
            } else if (KoOo0KKoOK.getInstance().getKeys(uuid, type) > 0) {
               KoOo0KKoOK.getInstance().setKeys(uuid, type, 0);
               changed = true;
            }
         }

         if (changed) {
            touched.add(uuid);
            publishInvalidation(uuid);
         }
      }

      affectedPlayers += touched.size();
      affectedPlayers += resetKeysInDatabase(types);
      KoOo0KKoOK.getInstance().clearCache();
      return affectedPlayers;
   }

   private static int resetKeysInDatabase(List<oOo0o0o0o0K> types) {
      if (o0KoOo0o0K.isMongoDB()) {
         DonutSMPCore.getInstance().getLogger().warning("[Crates] MongoDB bulk key reset is not supported; reset applied to known players only.");
         return 0;
      }

      String table = discoverCrateKeysTable();
      if (table == null) {
         return 0;
      }

      String typeColumn = discoverTypeColumn(table);
      String keysColumn = discoverKeysColumn(table);
      if (typeColumn == null || keysColumn == null) {
         return 0;
      }

      int rows = 0;
      try (Connection connection = o0KoOo0o0K.getConnection()) {
         for (oOo0o0o0o0K type : types) {
            String sql = "UPDATE " + table + " SET " + keysColumn + " = 0 WHERE " + typeColumn + " = ?";
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
               statement.setString(1, type.getConfigKey());
               rows += statement.executeUpdate();
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Crates] Failed bulk key reset: " + exception.getMessage());
      }

      return rows;
   }

   private static String discoverCrateKeysTable() {
      try (Connection connection = o0KoOo0o0K.getConnection()) {
         DatabaseMetaData meta = connection.getMetaData();
         try (ResultSet tables = meta.getTables(null, null, "%", new String[]{"TABLE"})) {
            while (tables.next()) {
               String name = tables.getString("TABLE_NAME");
               if (name == null) {
                  continue;
               }
               String lower = name.toLowerCase(Locale.ROOT);
               if (lower.contains("crate") && lower.contains("key")) {
                  return name;
               }
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Crates] Failed to inspect database tables: " + exception.getMessage());
      }
      return null;
   }

   private static String discoverTypeColumn(String table) {
      return discoverColumn(table, "type", "crate_type", "crate");
   }

   private static String discoverKeysColumn(String table) {
      return discoverColumn(table, "keys", "amount", "key_count", "count");
   }

   private static String discoverColumn(String table, String... candidates) {
      try (Connection connection = o0KoOo0o0K.getConnection()) {
         DatabaseMetaData meta = connection.getMetaData();
         try (ResultSet columns = meta.getColumns(null, null, table, "%")) {
            while (columns.next()) {
               String name = columns.getString("COLUMN_NAME");
               if (name == null) {
                  continue;
               }
               for (String candidate : candidates) {
                  if (name.equalsIgnoreCase(candidate)) {
                     return name;
                  }
               }
            }
         }
      } catch (SQLException ignored) {
      }
      return null;
   }

   private static List<oOo0o0o0o0K> resolveTypes(Collection<String> typeIds) {
      ArrayList<oOo0o0o0o0K> types = new ArrayList<>();
      if (typeIds == null || typeIds.isEmpty()) {
         return types;
      }

      boolean all = typeIds.stream().anyMatch(id -> id != null && id.equalsIgnoreCase("all"));
      if (all) {
         for (String configured : CrateTypeRegistry.getConfiguredTypes()) {
            oOo0o0o0o0K type = CrateTypeRegistry.resolveRuntimeType(configured);
            if (type != null) {
               types.add(type);
            }
         }
         return types;
      }

      for (String typeId : typeIds) {
         oOo0o0o0o0K type = requireConfiguredRuntimeType(typeId);
         if (type != null) {
            types.add(type);
         }
      }
      return types;
   }

   public static oOo0o0o0o0K requireConfiguredRuntimeType(String typeId) {
      if (!CrateTypeRegistry.isConfigured(typeId)) {
         return null;
      }
      oOo0o0o0o0K type = CrateTypeRegistry.resolveRuntimeType(typeId);
      if (type == null) {
         DonutSMPCore.getInstance().getLogger().warning(
            "[Crates] Type '" + typeId + "' is configured but not registered in the runtime crate engine. "
               + "Add a matching runtime type or use an existing id: " + CrateTypeRegistry.formatTypeList()
         );
      }
      return type;
   }

   private static void publishInvalidation(UUID uuid) {
      CrossServerPlayerTracker tracker = CrossServerPlayerTracker.getInstance();
      if (tracker != null) {
         tracker.publishCrateInvalidation(uuid);
      }
   }
}
