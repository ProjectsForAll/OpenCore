package gg.drak.opendonut.collections;

import org.bukkit.Material;

/**
 * One collection: what counts toward it and the amounts that complete each level.
 *
 * @param tiers ascending amounts; level {@code n} is complete at {@code tiers[n - 1]}
 */
public record CollectionDefinition(String id, CollectionCategory category, Material icon, String displayName, long[] tiers) {
    /** The completed level for {@code amount}, from 0 to {@code tiers.length}. */
    public int tier(long amount) {
        int tier = 0;
        for (long threshold : tiers) {
            if (amount < threshold) {
                break;
            }
            tier++;
        }
        return tier;
    }

    public int levels() {
        return tiers.length;
    }

    public boolean maxed(long amount) {
        return tiers.length > 0 && amount >= tiers[tiers.length - 1];
    }

    /** The amount that completes {@code level} (1-based), or 0 outside the range. */
    public long threshold(int level) {
        return level < 1 || level > tiers.length ? 0L : tiers[level - 1];
    }

    /** The amount for the next level, or the last level's amount once maxed. */
    public long next(long amount) {
        for (long threshold : tiers) {
            if (amount < threshold) {
                return threshold;
            }
        }
        return tiers.length == 0 ? 0L : tiers[tiers.length - 1];
    }
}
