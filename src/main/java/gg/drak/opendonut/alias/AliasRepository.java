package gg.drak.opendonut.alias;

import gg.drak.opendonut.DonutSMPCore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import skido.o0KoOo0o0K;

public final class AliasRepository {
   public AliasRepository() {
      this.createTables();
   }

   private void createTables() {
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_custom_aliases ("
            + "alias_name VARCHAR(64) PRIMARY KEY,"
            + "permission_node VARCHAR(128),"
            + "tab_completes TEXT,"
            + "add_tab TINYINT NOT NULL DEFAULT 0,"
            + "requires_perm TINYINT NOT NULL DEFAULT 0,"
            + "tab_complete TINYINT NOT NULL DEFAULT 1,"
            + "exact_match TINYINT NOT NULL DEFAULT 0"
            + ")"
      );
      // Migrations for DBs created before these columns existed in CREATE TABLE.
      this.addColumnIfMissing("donut_custom_aliases", "requires_perm", "TINYINT NOT NULL DEFAULT 0");
      this.addColumnIfMissing("donut_custom_aliases", "tab_complete", "TINYINT NOT NULL DEFAULT 1");
      this.addColumnIfMissing("donut_custom_aliases", "exact_match", "TINYINT NOT NULL DEFAULT 0");
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_custom_alias_commands ("
            + "alias_name VARCHAR(64) NOT NULL,"
            + "branch_key VARCHAR(64) NOT NULL DEFAULT '',"
            + "line_order INT NOT NULL,"
            + "command_line TEXT NOT NULL,"
            + "PRIMARY KEY (alias_name, branch_key, line_order)"
            + ")"
      );
   }

   private void execute(String sql) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.executeUpdate();
      } catch (SQLException exception) {
         if (isDuplicateColumn(exception)) {
            return;
         }
         DonutSMPCore.getInstance().getLogger().severe("[Aliases] Failed to create table: " + exception.getMessage());
      }
   }

   private void addColumnIfMissing(String table, String column, String definition) {
      if (this.columnExists(table, column)) {
         return;
      }
      this.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
   }

   private boolean columnExists(String table, String column) {
      String sql = o0KoOo0o0K.isMySql()
         ? "SELECT 1 FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ? LIMIT 1"
         : "SELECT 1 FROM pragma_table_info(?) WHERE name = ? LIMIT 1";
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, table);
         statement.setString(2, column);
         try (ResultSet result = statement.executeQuery()) {
            return result.next();
         }
      } catch (SQLException exception) {
         // Fall through to ADD COLUMN; duplicate errors are ignored by execute().
         return false;
      }
   }

   private static boolean isDuplicateColumn(SQLException exception) {
      String message = exception.getMessage();
      if (message == null) {
         return false;
      }
      String lower = message.toLowerCase(Locale.ROOT);
      return lower.contains("duplicate column") || lower.contains("already exists");
   }

   public Map<String, CustomAlias> loadAll() {
      LinkedHashMap<String, CustomAlias.Builder> builders = new LinkedHashMap<>();

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT alias_name, permission_node, tab_completes, add_tab, requires_perm, tab_complete, exact_match FROM donut_custom_aliases ORDER BY alias_name"
         );
         ResultSet result = statement.executeQuery()
      ) {
         while (result.next()) {
            String aliasName = result.getString("alias_name").toLowerCase(Locale.ROOT);
            builders.put(
               aliasName,
               CustomAlias.builder(aliasName)
                  .permission(result.getString("permission_node"))
                  .requiresPerm(readBooleanColumn(result, "requires_perm"))
                  .tabComplete(readBooleanColumn(result, "tab_complete", true))
                  .exact(readBooleanColumn(result, "exact_match"))
                  .tabCompletes(parseTabCompletes(result.getString("tab_completes")))
                  .addTab(result.getInt("add_tab") == 1)
            );
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Aliases] Failed to load aliases: " + exception.getMessage());
         return Map.of();
      }

      Map<String, Map<String, List<String>>> commandLines = this.loadCommandLines();
      for (Map.Entry<String, Map<String, List<String>>> entry : commandLines.entrySet()) {
         CustomAlias.Builder builder = builders.get(entry.getKey());
         if (builder == null) {
            continue;
         }
         List<CustomAlias.Branch> branches = new ArrayList<>();
         for (Map.Entry<String, List<String>> branchEntry : entry.getValue().entrySet()) {
            branches.add(new CustomAlias.Branch(branchEntry.getKey(), branchEntry.getValue()));
         }
         builder.branches(branches);
      }

      LinkedHashMap<String, CustomAlias> aliases = new LinkedHashMap<>();
      for (Map.Entry<String, CustomAlias.Builder> entry : builders.entrySet()) {
         aliases.put(entry.getKey(), entry.getValue().build());
      }
      return aliases;
   }

   private Map<String, Map<String, List<String>>> loadCommandLines() {
      Map<String, Map<String, List<String>>> grouped = new HashMap<>();

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT alias_name, branch_key, command_line FROM donut_custom_alias_commands ORDER BY alias_name, branch_key, line_order"
         );
         ResultSet result = statement.executeQuery()
      ) {
         while (result.next()) {
            String aliasName = result.getString("alias_name").toLowerCase(Locale.ROOT);
            String branchKey = normalizeBranchKey(result.getString("branch_key"));
            grouped.computeIfAbsent(aliasName, ignored -> new LinkedHashMap<>())
               .computeIfAbsent(branchKey, ignored -> new ArrayList<>())
               .add(result.getString("command_line"));
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Aliases] Failed to load alias commands: " + exception.getMessage());
      }

      return grouped;
   }

   public boolean saveAlias(CustomAlias alias) {
      String aliasName = alias.name().toLowerCase(Locale.ROOT);
      try (Connection connection = o0KoOo0o0K.getConnection()) {
         connection.setAutoCommit(false);
         try {
            this.deleteAliasInternal(connection, aliasName);

            try (PreparedStatement statement = connection.prepareStatement(
               "INSERT INTO donut_custom_aliases (alias_name, permission_node, tab_completes, add_tab, requires_perm, tab_complete, exact_match) VALUES (?, ?, ?, ?, ?, ?, ?)"
            )) {
               statement.setString(1, aliasName);
               statement.setString(2, alias.permission());
               statement.setString(3, serializeTabCompletes(alias.tabCompletes()));
               statement.setInt(4, alias.addTab() ? 1 : 0);
               statement.setInt(5, alias.requiresPerm() ? 1 : 0);
               statement.setInt(6, alias.tabComplete() ? 1 : 0);
               statement.setInt(7, alias.exact() ? 1 : 0);
               statement.executeUpdate();
            }

            try (PreparedStatement statement = connection.prepareStatement(
               "INSERT INTO donut_custom_alias_commands (alias_name, branch_key, line_order, command_line) VALUES (?, ?, ?, ?)"
            )) {
               for (CustomAlias.Branch branch : alias.branches()) {
                  int line = 0;
                  for (String commandLine : branch.commands()) {
                     statement.setString(1, aliasName);
                     statement.setString(2, normalizeBranchKey(branch.matchKey()));
                     statement.setInt(3, line++);
                     statement.setString(4, commandLine);
                     statement.addBatch();
                  }
               }
               statement.executeBatch();
            }

            connection.commit();
            return true;
         } catch (SQLException exception) {
            connection.rollback();
            DonutSMPCore.getInstance().getLogger().warning("[Aliases] Failed to save alias " + aliasName + ": " + exception.getMessage());
            return false;
         } finally {
            connection.setAutoCommit(true);
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Aliases] Failed to save alias " + aliasName + ": " + exception.getMessage());
         return false;
      }
   }

   public boolean deleteAlias(String aliasName) {
      try (Connection connection = o0KoOo0o0K.getConnection()) {
         return this.deleteAliasInternal(connection, aliasName.toLowerCase(Locale.ROOT));
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Aliases] Failed to delete alias: " + exception.getMessage());
         return false;
      }
   }

   private boolean deleteAliasInternal(Connection connection, String aliasName) throws SQLException {
      try (PreparedStatement commands = connection.prepareStatement("DELETE FROM donut_custom_alias_commands WHERE alias_name = ?")) {
         commands.setString(1, aliasName);
         commands.executeUpdate();
      }
      try (PreparedStatement alias = connection.prepareStatement("DELETE FROM donut_custom_aliases WHERE alias_name = ?")) {
         alias.setString(1, aliasName);
         return alias.executeUpdate() > 0;
      }
   }

   private static String normalizeBranchKey(String branchKey) {
      if (branchKey == null || branchKey.isEmpty()) {
         return "";
      }
      return branchKey;
   }

   private static List<String> parseTabCompletes(String raw) {
      if (raw == null || raw.isBlank()) {
         return List.of();
      }
      String[] lines = raw.split("\\n");
      List<String> result = new ArrayList<>();
      for (String line : lines) {
         if (!line.isBlank()) {
            result.add(line);
         }
      }
      return result;
   }

   private static boolean readBooleanColumn(ResultSet result, String column) throws SQLException {
      return readBooleanColumn(result, column, false);
   }

   private static boolean readBooleanColumn(ResultSet result, String column, boolean defaultValue) throws SQLException {
      try {
         return result.getInt(column) == 1;
      } catch (SQLException exception) {
         return defaultValue;
      }
   }

   private static String serializeTabCompletes(List<String> tabCompletes) {
      if (tabCompletes == null || tabCompletes.isEmpty()) {
         return null;
      }
      return String.join("\n", tabCompletes);
   }
}
