package gg.drak.opendonut.tags;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;
import gg.drak.opendonut.util.ChatText;

/**
 * In-memory cache and access checks for chat tags.
 */
public final class TagManager {
   private static TagManager instance;

   private final TagRepository repository;
   private final Map<String, String> tagDisplays = new ConcurrentHashMap<>();
   private final Set<String> groups = ConcurrentHashMap.newKeySet();
   private final Map<String, Set<String>> groupMembers = new ConcurrentHashMap<>();
   private final Map<UUID, Set<String>> grantedTags = new ConcurrentHashMap<>();
   private final Map<UUID, String> activeTagIds = new ConcurrentHashMap<>();

   public TagManager(TagRepository repository) {
      this.repository = repository;
      instance = this;
      this.reloadFromDatabase();
   }

   public static TagManager getInstance() {
      return instance;
   }

   public void reloadFromDatabase() {
      this.tagDisplays.clear();
      this.tagDisplays.putAll(this.repository.loadAllTags());
      this.groups.clear();
      this.groups.addAll(this.repository.loadAllGroups());
      this.groupMembers.clear();
      this.groupMembers.putAll(this.repository.loadGroupMembers());
   }

   public void loadPlayer(UUID uuid) {
      this.grantedTags.put(uuid, this.repository.loadGrantedTags(uuid));
      String active = this.repository.loadActiveTagId(uuid);
      if (active == null) {
         this.activeTagIds.remove(uuid);
      } else {
         this.activeTagIds.put(uuid, active);
      }
   }

   public void unloadPlayer(UUID uuid) {
      this.grantedTags.remove(uuid);
      this.activeTagIds.remove(uuid);
   }

   public Set<String> getAllTagIds() {
      return Collections.unmodifiableSet(this.tagDisplays.keySet());
   }

   public Set<String> getAllGroupIds() {
      return Collections.unmodifiableSet(this.groups);
   }

   public String getDisplay(String tagId) {
      return this.tagDisplays.get(tagId);
   }

   public boolean tagExists(String tagId) {
      return this.tagDisplays.containsKey(tagId);
   }

   public boolean groupExists(String groupId) {
      return this.groups.contains(groupId);
   }

   public boolean createTag(String tagId, String display) {
      if (!this.repository.createTag(tagId, display)) {
         return false;
      }
      this.tagDisplays.put(tagId, display);
      return true;
   }

   public boolean setTagDisplay(String tagId, String display) {
      if (!this.tagExists(tagId)) {
         return false;
      }
      if (!this.repository.updateTagDisplay(tagId, display)) {
         return false;
      }
      this.tagDisplays.put(tagId, display);
      return true;
   }

   public boolean removeTag(String tagId) {
      if (!this.tagExists(tagId)) {
         return false;
      }
      if (!this.repository.deleteTag(tagId)) {
         return false;
      }

      this.tagDisplays.remove(tagId);
      for (Set<String> members : this.groupMembers.values()) {
         members.remove(tagId);
      }
      for (Set<String> grants : this.grantedTags.values()) {
         grants.remove(tagId);
      }
      this.activeTagIds.entrySet().removeIf(entry -> tagId.equals(entry.getValue()));
      return true;
   }

   public boolean createGroup(String groupId) {
      if (!this.repository.createGroup(groupId)) {
         return false;
      }
      this.groups.add(groupId);
      this.groupMembers.putIfAbsent(groupId, ConcurrentHashMap.newKeySet());
      return true;
   }

   public boolean addTagToGroup(String groupId, String tagId) {
      if (!this.repository.addTagToGroup(groupId, tagId)) {
         return false;
      }
      this.groupMembers.computeIfAbsent(groupId, ignored -> ConcurrentHashMap.newKeySet()).add(tagId);
      return true;
   }

   public boolean removeTagFromGroup(String groupId, String tagId) {
      if (!this.repository.removeTagFromGroup(groupId, tagId)) {
         return false;
      }
      Set<String> members = this.groupMembers.get(groupId);
      if (members != null) {
         members.remove(tagId);
      }
      return true;
   }

   public int grantTag(UUID uuid, String tagId) {
      if (!this.tagExists(tagId)) {
         return 0;
      }
      if (!this.repository.grantTag(uuid, tagId)) {
         return -1;
      }
      this.grantedTags.computeIfAbsent(uuid, ignored -> ConcurrentHashMap.newKeySet()).add(tagId);
      return 1;
   }

   public int grantGroup(UUID uuid, String groupId) {
      if (!this.groupExists(groupId)) {
         return 0;
      }

      List<String> tagIds = this.repository.getTagsInGroup(groupId);
      if (tagIds.isEmpty()) {
         return -2;
      }

      int granted = 0;
      for (String tagId : tagIds) {
         int result = this.grantTag(uuid, tagId);
         if (result == 1) {
            granted++;
         }
      }
      return granted;
   }

   public boolean hasTagAccess(Player player, String tagId) {
      if (player.hasPermission("donuttags.tag." + tagId)) {
         return true;
      }

      Set<String> grants = this.grantedTags.get(player.getUniqueId());
      if (grants != null && grants.contains(tagId)) {
         return true;
      }

      for (Map.Entry<String, Set<String>> entry : this.groupMembers.entrySet()) {
         Set<String> members = entry.getValue();
         if (members != null && members.contains(tagId) && player.hasPermission("donuttags.group." + entry.getKey())) {
            return true;
         }
      }

      return false;
   }

   public List<String> getAccessibleTagIds(Player player) {
      ArrayList<String> accessible = new ArrayList<>();

      for (String tagId : this.tagDisplays.keySet()) {
         if (this.hasTagAccess(player, tagId)) {
            accessible.add(tagId);
         }
      }

      Collections.sort(accessible);
      return accessible;
   }

   public String getActiveTagId(UUID uuid) {
      return this.activeTagIds.get(uuid);
   }

   public String getActiveTagDisplay(Player player) {
      String tagId = this.getActiveTagId(player.getUniqueId());
      if (tagId == null) {
         return "";
      }
      if (!this.hasTagAccess(player, tagId)) {
         return "";
      }
      String display = this.getDisplay(tagId);
      return display == null ? "" : LegacyColors.color(display);
   }

   public boolean setActiveTag(Player player, String tagId) {
      if (!this.hasTagAccess(player, tagId)) {
         return false;
      }
      this.repository.setActiveTag(player.getUniqueId(), tagId);
      this.activeTagIds.put(player.getUniqueId(), tagId);
      return true;
   }

   public void clearActiveTag(Player player) {
      this.repository.clearActiveTag(player.getUniqueId());
      this.activeTagIds.remove(player.getUniqueId());
   }

   public Set<String> getGroupsForTag(String tagId) {
      HashSet<String> containing = new HashSet<>();
      for (Map.Entry<String, Set<String>> entry : this.groupMembers.entrySet()) {
         Set<String> members = entry.getValue();
         if (members != null && members.contains(tagId)) {
            containing.add(entry.getKey());
         }
      }
      return containing;
   }
}
