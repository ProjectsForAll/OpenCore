package gg.drak.opencore.tags;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.core.PlayerLifecycle;
import gg.drak.opencore.database.Database;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;

/**
 * Chat tags. A player can use a tag when they hold {@code opencore.tags.tag.<id>}, were
 * granted it (by staff or a credit-shop purchase), or hold {@code opencore.tags.group.<group>}
 * for a group that contains it. Tag definitions are cached for everyone; grants and the
 * active selection are cached per online player.
 */
public final class TagModule implements Module, PlayerLifecycle.PlayerData {
    /**
     * {@code %opencore_tag_<tag-id>%} is that tag's display, whoever it is shown to. The built-in
     * {@code tag_left} and {@code tag_right} values win over tags with those ids.
     */
    private static final String PLACEHOLDER_PREFIX = "tag_";

    private final OpenCore plugin = OpenCore.getInstance();
    private final Map<String, String> displays = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> groups = new ConcurrentHashMap<>();
    private final Map<UUID, Set<String>> grants = new ConcurrentHashMap<>();
    private final Map<UUID, String> active = new ConcurrentHashMap<>();
    private String tags;
    private String groupTable;
    private String members;
    private String grantTable;
    private String activeTable;

    @Override
    public void enable() {
        Database db = plugin.getDatabase();
        tags = db.table("tags");
        groupTable = db.table("tag_groups");
        members = db.table("tag_group_members");
        grantTable = db.table("tag_grants");
        activeTable = db.table("tag_active");
        db.schema(
                "CREATE TABLE IF NOT EXISTS " + tags + " (tag_id VARCHAR(64) NOT NULL PRIMARY KEY, display TEXT NOT NULL)",
                "CREATE TABLE IF NOT EXISTS " + groupTable + " (group_id VARCHAR(64) NOT NULL PRIMARY KEY)",
                "CREATE TABLE IF NOT EXISTS " + members + " (group_id VARCHAR(64) NOT NULL, tag_id VARCHAR(64) NOT NULL, PRIMARY KEY (group_id, tag_id))",
                "CREATE TABLE IF NOT EXISTS " + grantTable + " (uuid VARCHAR(36) NOT NULL, tag_id VARCHAR(64) NOT NULL, PRIMARY KEY (uuid, tag_id))",
                "CREATE TABLE IF NOT EXISTS " + activeTable + " (uuid VARCHAR(36) NOT NULL PRIMARY KEY, tag_id VARCHAR(64) NOT NULL)");
        loadDefinitions();
        plugin.getLifecycle().register(this);
        plugin.getValues().addResolver(() -> ids().stream().map(id -> PLACEHOLDER_PREFIX + id).toList(),
                (player, key) -> key.startsWith(PLACEHOLDER_PREFIX) ? display(key.substring(PLACEHOLDER_PREFIX.length())) : null);
        new TagsCommand();
        new TagCommand();
    }

    @Override
    public void reloadStoredData() {
        loadDefinitions();
    }

    private void loadDefinitions() {
        Database db = plugin.getDatabase();
        displays.clear();
        groups.clear();
        db.query("SELECT tag_id, display FROM " + tags, row -> displays.put(row.getString(1), row.getString(2)));
        db.query("SELECT group_id FROM " + groupTable, row -> groups.put(row.getString(1), ConcurrentHashMap.newKeySet()));
        db.query("SELECT group_id, tag_id FROM " + members, row ->
                groups.computeIfAbsent(row.getString(1), ignored -> ConcurrentHashMap.newKeySet()).add(row.getString(2)));
    }

    @Override
    public void load(UUID uuid, String name) {
        Set<String> granted = ConcurrentHashMap.newKeySet();
        plugin.getDatabase().query("SELECT tag_id FROM " + grantTable + " WHERE uuid = ?", row -> granted.add(row.getString(1)), uuid);
        grants.put(uuid, granted);
        plugin.getDatabase().queryOne("SELECT tag_id FROM " + activeTable + " WHERE uuid = ?", row -> row.getString(1), uuid)
                .ifPresentOrElse(tag -> active.put(uuid, tag), () -> active.remove(uuid));
    }

    @Override
    public void unload(Player player) {
        grants.remove(player.getUniqueId());
        active.remove(player.getUniqueId());
    }

    // ---- definitions -------------------------------------------------------------------

    public boolean exists(String tagId) {
        return displays.containsKey(tagId);
    }

    public String display(String tagId) {
        return displays.get(tagId);
    }

    public List<String> ids() {
        List<String> ids = new ArrayList<>(displays.keySet());
        Collections.sort(ids);
        return ids;
    }

    public boolean groupExists(String groupId) {
        return groups.containsKey(groupId);
    }

    public List<String> groupIds() {
        List<String> ids = new ArrayList<>(groups.keySet());
        Collections.sort(ids);
        return ids;
    }

    public void create(String tagId, String display) {
        displays.put(tagId, display);
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                plugin.getDatabase().upsert(tags, new String[]{"tag_id"}, new String[]{"display"}), tagId, display));
    }

    public void remove(String tagId) {
        displays.remove(tagId);
        groups.values().forEach(set -> set.remove(tagId));
        grants.values().forEach(set -> set.remove(tagId));
        active.values().removeIf(tagId::equals);
        plugin.getDatabase().run(() -> {
            plugin.getDatabase().update("DELETE FROM " + members + " WHERE tag_id = ?", tagId);
            plugin.getDatabase().update("DELETE FROM " + grantTable + " WHERE tag_id = ?", tagId);
            plugin.getDatabase().update("DELETE FROM " + activeTable + " WHERE tag_id = ?", tagId);
            plugin.getDatabase().update("DELETE FROM " + tags + " WHERE tag_id = ?", tagId);
        });
    }

    public void createGroup(String groupId) {
        groups.putIfAbsent(groupId, ConcurrentHashMap.newKeySet());
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                plugin.getDatabase().upsert(groupTable, new String[]{"group_id"}, new String[0]), groupId));
    }

    public boolean addToGroup(String groupId, String tagId) {
        boolean added = groups.computeIfAbsent(groupId, ignored -> ConcurrentHashMap.newKeySet()).add(tagId);
        if (added) {
            plugin.getDatabase().run(() -> plugin.getDatabase().update(
                    plugin.getDatabase().upsert(members, new String[]{"group_id", "tag_id"}, new String[0]), groupId, tagId));
        }
        return added;
    }

    public boolean removeFromGroup(String groupId, String tagId) {
        Set<String> set = groups.get(groupId);
        boolean removed = set != null && set.remove(tagId);
        if (removed) {
            plugin.getDatabase().run(() -> plugin.getDatabase().update(
                    "DELETE FROM " + members + " WHERE group_id = ? AND tag_id = ?", groupId, tagId));
        }
        return removed;
    }

    public List<String> tagsInGroup(String groupId) {
        List<String> ids = new ArrayList<>(groups.getOrDefault(groupId, Set.of()));
        Collections.sort(ids);
        return ids;
    }

    // ---- grants & selection ------------------------------------------------------------

    /** @return false when the player already had the tag granted */
    public boolean grant(UUID uuid, String tagId) {
        Set<String> cached = grants.get(uuid);
        if (cached != null && !cached.add(tagId)) {
            return false;
        }
        if (cached == null) {
            boolean exists = plugin.getDatabase().supply(() -> plugin.getDatabase().queryOne(
                    "SELECT 1 FROM " + grantTable + " WHERE uuid = ? AND tag_id = ?", row -> true, uuid, tagId).isPresent()).join();
            if (exists) {
                return false;
            }
        }
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                plugin.getDatabase().upsert(grantTable, new String[]{"uuid", "tag_id"}, new String[0]), uuid, tagId));
        return true;
    }

    public void revoke(UUID uuid, String tagId) {
        Set<String> cached = grants.get(uuid);
        if (cached != null) {
            cached.remove(tagId);
        }
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                "DELETE FROM " + grantTable + " WHERE uuid = ? AND tag_id = ?", uuid, tagId));
    }

    public boolean canUse(Player player, String tagId) {
        if (!exists(tagId)) {
            return false;
        }
        if (PermissionHelper.has(player, "opencore.tags.tag." + tagId)) {
            return true;
        }
        Set<String> granted = grants.get(player.getUniqueId());
        if (granted != null && granted.contains(tagId)) {
            return true;
        }
        for (Map.Entry<String, Set<String>> group : groups.entrySet()) {
            if (group.getValue().contains(tagId) && PermissionHelper.has(player, "opencore.tags.group." + group.getKey())) {
                return true;
            }
        }
        return false;
    }

    public List<String> usable(Player player) {
        List<String> out = new ArrayList<>();
        for (String id : ids()) {
            if (canUse(player, id)) {
                out.add(id);
            }
        }
        return out;
    }

    public String activeId(UUID uuid) {
        return active.get(uuid);
    }

    /** The coloured display of the player's active tag, or an empty string. */
    public String activeDisplay(Player player) {
        String id = active.get(player.getUniqueId());
        if (id == null || !canUse(player, id)) {
            return "";
        }
        String display = displays.get(id);
        return display == null ? "" : display;
    }

    public boolean select(Player player, String tagId) {
        if (!canUse(player, tagId)) {
            return false;
        }
        active.put(player.getUniqueId(), tagId);
        UUID uuid = player.getUniqueId();
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                plugin.getDatabase().upsert(activeTable, new String[]{"uuid"}, new String[]{"tag_id"}), uuid, tagId));
        return true;
    }

    public void clear(UUID uuid) {
        active.remove(uuid);
        plugin.getDatabase().run(() -> plugin.getDatabase().update("DELETE FROM " + activeTable + " WHERE uuid = ?", uuid));
    }

    /** Removes a player's grants and selection (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        Set<String> cached = grants.get(uuid);
        if (cached != null) {
            cached.clear();
        }
        active.remove(uuid);
        plugin.getDatabase().run(() -> {
            plugin.getDatabase().update("DELETE FROM " + grantTable + " WHERE uuid = ?", uuid);
            plugin.getDatabase().update("DELETE FROM " + activeTable + " WHERE uuid = ?", uuid);
        });
    }
}
