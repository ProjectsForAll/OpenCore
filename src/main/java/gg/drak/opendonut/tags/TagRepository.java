package gg.drak.opendonut.tags;

import gg.drak.opendonut.DonutSMPCore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import skido.o0KoOo0o0K;

/**
 * Persists chat tag definitions, groups, grants, and active selections.
 */
public final class TagRepository {
   public TagRepository() {
      this.createTables();
   }

   private void createTables() {
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_chat_tags ("
            + "tag_id VARCHAR(64) PRIMARY KEY,"
            + "display TEXT NOT NULL"
            + ")"
      );
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_chat_tag_groups ("
            + "group_id VARCHAR(64) PRIMARY KEY"
            + ")"
      );
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_chat_tag_group_members ("
            + "group_id VARCHAR(64) NOT NULL,"
            + "tag_id VARCHAR(64) NOT NULL,"
            + "PRIMARY KEY (group_id, tag_id)"
            + ")"
      );
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_chat_tag_grants ("
            + "uuid VARCHAR(36) NOT NULL,"
            + "tag_id VARCHAR(64) NOT NULL,"
            + "PRIMARY KEY (uuid, tag_id)"
            + ")"
      );
      this.execute(
         "CREATE TABLE IF NOT EXISTS donut_chat_tag_active ("
            + "uuid VARCHAR(36) PRIMARY KEY,"
            + "tag_id VARCHAR(64)"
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
         DonutSMPCore.getInstance().getLogger().severe("[Tags] Failed to create table: " + exception.getMessage());
      }
   }

   public Map<String, String> loadAllTags() {
      HashMap<String, String> tags = new HashMap<>();

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement("SELECT tag_id, display FROM donut_chat_tags");
         ResultSet result = statement.executeQuery()
      ) {
         while (result.next()) {
            tags.put(result.getString("tag_id"), result.getString("display"));
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Tags] Failed to load tags: " + exception.getMessage());
      }

      return tags;
   }

   public Set<String> loadAllGroups() {
      HashSet<String> groups = new HashSet<>();

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement("SELECT group_id FROM donut_chat_tag_groups");
         ResultSet result = statement.executeQuery()
      ) {
         while (result.next()) {
            groups.add(result.getString("group_id"));
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Tags] Failed to load groups: " + exception.getMessage());
      }

      return groups;
   }

   public Map<String, Set<String>> loadGroupMembers() {
      HashMap<String, Set<String>> members = new HashMap<>();

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement("SELECT group_id, tag_id FROM donut_chat_tag_group_members");
         ResultSet result = statement.executeQuery()
      ) {
         while (result.next()) {
            members.computeIfAbsent(result.getString("group_id"), ignored -> new HashSet<>()).add(result.getString("tag_id"));
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Tags] Failed to load group members: " + exception.getMessage());
      }

      return members;
   }

   public boolean createTag(String tagId, String display) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT IGNORE INTO donut_chat_tags (tag_id, display) VALUES (?, ?)"
         : "INSERT OR IGNORE INTO donut_chat_tags (tag_id, display) VALUES (?, ?)";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, tagId);
         statement.setString(2, display);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Tags] Failed to create tag '" + tagId + "': " + exception.getMessage());
         return false;
      }
   }

   public boolean updateTagDisplay(String tagId, String display) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "UPDATE donut_chat_tags SET display = ? WHERE tag_id = ?"
         )
      ) {
         statement.setString(1, display);
         statement.setString(2, tagId);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Tags] Failed to update tag '" + tagId + "': " + exception.getMessage());
         return false;
      }
   }

   public boolean deleteTag(String tagId) {
      try (Connection connection = o0KoOo0o0K.getConnection()) {
         this.deleteByTagId(connection, "DELETE FROM donut_chat_tag_group_members WHERE tag_id = ?", tagId);
         this.deleteByTagId(connection, "DELETE FROM donut_chat_tag_grants WHERE tag_id = ?", tagId);
         this.deleteByTagId(connection, "DELETE FROM donut_chat_tag_active WHERE tag_id = ?", tagId);

         try (PreparedStatement statement = connection.prepareStatement("DELETE FROM donut_chat_tags WHERE tag_id = ?")) {
            statement.setString(1, tagId);
            return statement.executeUpdate() > 0;
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Tags] Failed to delete tag '" + tagId + "': " + exception.getMessage());
         return false;
      }
   }

   private void deleteByTagId(Connection connection, String sql, String tagId) throws SQLException {
      try (PreparedStatement statement = connection.prepareStatement(sql)) {
         statement.setString(1, tagId);
         statement.executeUpdate();
      }
   }

   public boolean createGroup(String groupId) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT IGNORE INTO donut_chat_tag_groups (group_id) VALUES (?)"
         : "INSERT OR IGNORE INTO donut_chat_tag_groups (group_id) VALUES (?)";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, groupId);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Tags] Failed to create group '" + groupId + "': " + exception.getMessage());
         return false;
      }
   }

   public boolean addTagToGroup(String groupId, String tagId) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT IGNORE INTO donut_chat_tag_group_members (group_id, tag_id) VALUES (?, ?)"
         : "INSERT OR IGNORE INTO donut_chat_tag_group_members (group_id, tag_id) VALUES (?, ?)";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, groupId);
         statement.setString(2, tagId);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Tags] Failed to add tag to group: " + exception.getMessage());
         return false;
      }
   }

   public boolean removeTagFromGroup(String groupId, String tagId) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "DELETE FROM donut_chat_tag_group_members WHERE group_id = ? AND tag_id = ?"
         )
      ) {
         statement.setString(1, groupId);
         statement.setString(2, tagId);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Tags] Failed to remove tag from group: " + exception.getMessage());
         return false;
      }
   }

   public List<String> getTagsInGroup(String groupId) {
      ArrayList<String> tags = new ArrayList<>();

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT tag_id FROM donut_chat_tag_group_members WHERE group_id = ?"
         )
      ) {
         statement.setString(1, groupId);
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               tags.add(result.getString("tag_id"));
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Tags] Failed to query group tags: " + exception.getMessage());
      }

      return tags;
   }

   public boolean grantTag(UUID uuid, String tagId) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT IGNORE INTO donut_chat_tag_grants (uuid, tag_id) VALUES (?, ?)"
         : "INSERT OR IGNORE INTO donut_chat_tag_grants (uuid, tag_id) VALUES (?, ?)";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setString(2, tagId);
         return statement.executeUpdate() > 0;
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Tags] Failed to grant tag: " + exception.getMessage());
         return false;
      }
   }

   public Set<String> loadGrantedTags(UUID uuid) {
      HashSet<String> tags = new HashSet<>();

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT tag_id FROM donut_chat_tag_grants WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
               tags.add(result.getString("tag_id"));
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Tags] Failed to load grants: " + exception.getMessage());
      }

      return tags;
   }

   public String loadActiveTagId(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(
            "SELECT tag_id FROM donut_chat_tag_active WHERE uuid = ?"
         )
      ) {
         statement.setString(1, uuid.toString());
         try (ResultSet result = statement.executeQuery()) {
            if (result.next()) {
               return result.getString("tag_id");
            }
         }
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Tags] Failed to load active tag: " + exception.getMessage());
      }

      return null;
   }

   public void setActiveTag(UUID uuid, String tagId) {
      String sql = o0KoOo0o0K.isMySql()
         ? "INSERT INTO donut_chat_tag_active (uuid, tag_id) VALUES (?, ?) "
            + "ON DUPLICATE KEY UPDATE tag_id = VALUES(tag_id)"
         : "INSERT INTO donut_chat_tag_active (uuid, tag_id) VALUES (?, ?) "
            + "ON CONFLICT(uuid) DO UPDATE SET tag_id = excluded.tag_id";

      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement(sql)
      ) {
         statement.setString(1, uuid.toString());
         statement.setString(2, tagId);
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Tags] Failed to set active tag: " + exception.getMessage());
      }
   }

   public void clearActiveTag(UUID uuid) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement("DELETE FROM donut_chat_tag_active WHERE uuid = ?")
      ) {
         statement.setString(1, uuid.toString());
         statement.executeUpdate();
      } catch (SQLException exception) {
         DonutSMPCore.getInstance().getLogger().warning("[Tags] Failed to clear active tag: " + exception.getMessage());
      }
   }

   public boolean tagExists(String tagId) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM donut_chat_tags WHERE tag_id = ? LIMIT 1")
      ) {
         statement.setString(1, tagId);
         try (ResultSet result = statement.executeQuery()) {
            return result.next();
         }
      } catch (SQLException exception) {
         return false;
      }
   }

   public boolean groupExists(String groupId) {
      try (
         Connection connection = o0KoOo0o0K.getConnection();
         PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM donut_chat_tag_groups WHERE group_id = ? LIMIT 1")
      ) {
         statement.setString(1, groupId);
         try (ResultSet result = statement.executeQuery()) {
            return result.next();
         }
      } catch (SQLException exception) {
         return false;
      }
   }
}
