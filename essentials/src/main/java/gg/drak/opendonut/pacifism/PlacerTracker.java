package gg.drak.opendonut.pacifism;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/**
 * Remembers for a short while who placed an explosive or hazard block (beds, anchors, TNT,
 * dripstone) or entity (end crystals, TNT minecarts, primed TNT), so the damage it does
 * later can be pinned on a player. Entries expire on their own; nothing needs cleaning up.
 */
public final class PlacerTracker {
    private static final long BLOCK_MILLIS = 60_000L;
    private static final long ENTITY_MILLIS = 300_000L;
    private static final int PRUNE_AT = 512;

    private final Map<String, Placed> blocks = new ConcurrentHashMap<>();
    private final Map<UUID, Placed> entities = new ConcurrentHashMap<>();

    private record Placed(UUID player, long until) {
        boolean live(long now) {
            return now < until;
        }
    }

    void trackBlock(Block block, Player placer) {
        long now = System.currentTimeMillis();
        prune(blocks, now);
        blocks.put(key(block.getLocation()), new Placed(placer.getUniqueId(), now + BLOCK_MILLIS));
    }

    void trackEntity(Entity entity, UUID placer) {
        long now = System.currentTimeMillis();
        prune(entities, now);
        entities.put(entity.getUniqueId(), new Placed(placer, now + ENTITY_MILLIS));
    }

    UUID placerAt(Location location) {
        Placed placed = blocks.get(key(location));
        return placed != null && placed.live(System.currentTimeMillis()) ? placed.player() : null;
    }

    UUID placerOf(Entity entity) {
        Placed placed = entities.get(entity.getUniqueId());
        return placed != null && placed.live(System.currentTimeMillis()) ? placed.player() : null;
    }

    private static <K> void prune(Map<K, Placed> map, long now) {
        if (map.size() >= PRUNE_AT) {
            map.values().removeIf(placed -> !placed.live(now));
        }
    }

    private static String key(Location location) {
        return location.getWorld().getName() + ';' + location.getBlockX() + ',' + location.getBlockY() + ',' + location.getBlockZ();
    }
}
