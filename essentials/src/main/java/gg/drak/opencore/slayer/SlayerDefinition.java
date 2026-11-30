package gg.drak.opencore.slayer;

import org.bukkit.Material;
import org.bukkit.entity.EntityType;

/**
 * One mob's slayer track: which entity counts toward it and the kills that complete each level.
 *
 * @param type the vanilla entity type, or null for a MythicMobs track, which counts the
 *             MythicMobs types mapped to it in {@link SlayerCatalog}
 * @param tiers ascending kill counts; level {@code n} is complete at {@code tiers[n - 1]}
 */
public record SlayerDefinition(String id, SlayerCategory category, EntityType type, Material icon, String displayName,
                               long[] tiers) {
    /** The completed level for {@code kills}, from 0 to {@code tiers.length}. */
    public int tier(long kills) {
        int tier = 0;
        for (long threshold : tiers) {
            if (kills < threshold) {
                break;
            }
            tier++;
        }
        return tier;
    }

    public int levels() {
        return tiers.length;
    }

    public boolean maxed(long kills) {
        return tiers.length > 0 && kills >= tiers[tiers.length - 1];
    }

    /** The kills that complete {@code level} (1-based), or 0 outside the range. */
    public long threshold(int level) {
        return level < 1 || level > tiers.length ? 0L : tiers[level - 1];
    }

    /** The kills for the next level, or the last level's kills once maxed. */
    public long next(long kills) {
        for (long threshold : tiers) {
            if (kills < threshold) {
                return threshold;
            }
        }
        return tiers.length == 0 ? 0L : tiers[tiers.length - 1];
    }
}
