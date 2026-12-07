package gg.drak.opencore.integration;

import java.util.Map;
import java.util.UUID;

/**
 * A LuckPerms group or player whose own permission nodes OpenCore edits, with a snapshot
 * of the context-free permission nodes set on it directly.
 *
 * @param group       whether this is a group rather than a player
 * @param name        the group's name or the player's name
 * @param uuid        the player's UUID, or null for a group
 * @param permissions lower-case node to value, for nodes set to true or false
 */
public record PermissionTarget(boolean group, String name, UUID uuid, Map<String, Boolean> permissions) {
}
