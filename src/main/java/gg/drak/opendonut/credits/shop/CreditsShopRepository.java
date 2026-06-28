package gg.drak.opendonut.credits.shop;

import gg.drak.opendonut.DonutSMPCore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import skido.o0KoOo0o0K;

public final class CreditsShopRepository {
   public CreditsShopRepository() {
      this.createTables();
   }

   private void createTables() {
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_credits_shop_tags ("
            + "tag_id VARCHAR(64) PRIMARY KEY,"
            + "enabled BOOLEAN NOT NULL DEFAULT 0,"
            + "price BIGINT NOT NULL DEFAULT 0"
            + ")"
      );
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_credits_shop_packages ("
            + "package_id VARCHAR(64) PRIMARY KEY,"
            + "display_name TEXT NOT NULL,"
            + "price BIGINT NOT NULL DEFAULT 0,"
            + "enabled BOOLEAN NOT NULL DEFAULT 0,"
            + "sort_order INT NOT NULL DEFAULT 0"
            + ")"
      );

      if (o0KoOo0o0K.isMySql()) {
         this.execute(
            "CREATE TABLE IF NOT EXISTS donut_credits_shop_commands ("
               + "id INT AUTO_INCREMENT PRIMARY KEY,"
               + "package_id VARCHAR(64) NOT NULL,"
               + "priority INT NOT NULL DEFAULT 0,"
               + "command TEXT NOT NULL"
               + ")"
         );
      } else {
         this.execute(
            "CREATE TABLE IF NOT EXISTS donut_credits_shop_commands ("
               + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
               + "package_id VARCHAR(64) NOT NULL,"
               + "priority INT NOT NULL DEFAULT 0,"
               + "command TEXT NOT NULL"
               + ")"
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
         DonutSMPCore.getInstance().getLogger().severe("[CreditsShop] Failed SQL: " + exception.getMessage());
      }
   }

   public Map<String, TagShopEntry> loadAllTagEntries() {
      HashMap<String, TagShopEntry> entries = new HashMap<>();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement("SELECT tag_id, enabled, price FROM donut_credits_shop_tags");
         ResultSet result = statement.executeQuery()
      ) {
         while (result.next()) {
            entries.put(
               result.getString("tag_id"),
               new TagShopEntry(result.getString("tag_id"), result.getBoolean("enabled"), result.getLong("price"))
            );
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[CreditsShop] Failed to load tag entries: " + exception.getMessage());
      }
      return entries;
   }

   public boolean saveTagEntry(String tagId, boolean enabled, long price) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_credits_shop_tags (tag_id, enabled, price) VALUES (?, ?, ?) ON DUPLICATE KEY UPDATE enabled = VALUES(enabled), price = VALUES(price)"
         : "INSERT INTO donut_credits_shop_tags (tag_id, enabled, price) VALUES (?, ?, ?) ON CONFLICT(tag_id) DO UPDATE SET enabled = excluded.enabled, price = excluded.price";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, tagId);
         statement.setBoolean(2, enabled);
         statement.setLong(3, price);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[CreditsShop] Failed to save tag entry: " + exception.getMessage());
         return false;
      }
   }

   public List<PackageEntry> loadAllPackages() {
      ArrayList<PackageEntry> packages = new ArrayList<>();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT package_id, display_name, price, enabled, sort_order FROM donut_credits_shop_packages ORDER BY sort_order, package_id"
         );
         ResultSet result = statement.executeQuery()
      ) {
         while (result.next()) {
            packages.add(new PackageEntry(
               result.getString("package_id"),
               result.getString("display_name"),
               result.getLong("price"),
               result.getBoolean("enabled"),
               result.getInt("sort_order")
            ));
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[CreditsShop] Failed to load packages: " + exception.getMessage());
      }
      return packages;
   }

   public boolean createPackage(String packageId, String displayName) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT IGNORE INTO donut_credits_shop_packages (package_id, display_name, price, enabled, sort_order) VALUES (?, ?, 0, 0, ?)"
         : "INSERT OR IGNORE INTO donut_credits_shop_packages (package_id, display_name, price, enabled, sort_order) VALUES (?, ?, 0, 0, ?)";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, packageId);
         statement.setString(2, displayName);
         statement.setInt(3, this.nextSortOrder());
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[CreditsShop] Failed to create package: " + exception.getMessage());
         return false;
      }
   }

   private int nextSortOrder() {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement("SELECT COALESCE(MAX(sort_order), 0) + 1 AS next_order FROM donut_credits_shop_packages");
         ResultSet result = statement.executeQuery()
      ) {
         if (result.next()) {
            return result.getInt("next_order");
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[CreditsShop] Failed to compute sort order: " + exception.getMessage());
      }
      return 0;
   }

   public boolean savePackage(PackageEntry entry) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_credits_shop_packages (package_id, display_name, price, enabled, sort_order) VALUES (?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE display_name = VALUES(display_name), price = VALUES(price), enabled = VALUES(enabled), sort_order = VALUES(sort_order)"
         : "INSERT INTO donut_credits_shop_packages (package_id, display_name, price, enabled, sort_order) VALUES (?, ?, ?, ?, ?) ON CONFLICT(package_id) DO UPDATE SET display_name = excluded.display_name, price = excluded.price, enabled = excluded.enabled, sort_order = excluded.sort_order";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, entry.packageId());
         statement.setString(2, entry.displayName());
         statement.setLong(3, entry.price());
         statement.setBoolean(4, entry.enabled());
         statement.setInt(5, entry.sortOrder());
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[CreditsShop] Failed to save package: " + exception.getMessage());
         return false;
      }
   }

   public List<CommandEntry> loadCommands(String packageId) {
      ArrayList<CommandEntry> commands = new ArrayList<>();
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT id, package_id, priority, command FROM donut_credits_shop_commands WHERE package_id = ? ORDER BY priority, id"
         )
      ) {
         statement.setString(1, packageId);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               commands.add(new CommandEntry(
                  result.getInt("id"),
                  result.getString("package_id"),
                  result.getInt("priority"),
                  result.getString("command")
               ));
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[CreditsShop] Failed to load commands: " + exception.getMessage());
      }
      return commands;
   }

   public boolean addCommand(String packageId, int priority, String command) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "INSERT INTO donut_credits_shop_commands (package_id, priority, command) VALUES (?, ?, ?)",
            Statement.RETURN_GENERATED_KEYS
         )
      ) {
         statement.setString(1, packageId);
         statement.setInt(2, priority);
         statement.setString(3, command);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[CreditsShop] Failed to add command: " + exception.getMessage());
         return false;
      }
   }

   public boolean updateCommandPriority(int commandId, int priority) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement("UPDATE donut_credits_shop_commands SET priority = ? WHERE id = ?")
      ) {
         statement.setInt(1, priority);
         statement.setInt(2, commandId);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[CreditsShop] Failed to update command priority: " + exception.getMessage());
         return false;
      }
   }

   public boolean deleteCommand(int commandId) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement("DELETE FROM donut_credits_shop_commands WHERE id = ?")
      ) {
         statement.setInt(1, commandId);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[CreditsShop] Failed to delete command: " + exception.getMessage());
         return false;
      }
   }

   public record TagShopEntry(String tagId, boolean enabled, long price) {
   }

   public record PackageEntry(String packageId, String displayName, long price, boolean enabled, int sortOrder) {
   }

   public record CommandEntry(int id, String packageId, int priority, String command) {
   }
}
