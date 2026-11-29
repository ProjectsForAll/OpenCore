package gg.drak.opencore.crates;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.economy.BalanceStore;
import java.util.Locale;

/**
 * What a crate charges in: vote credits for vote crates, gems for gem crates and shards for
 * shard crates. Each reward sets its own price in that currency.
 */
public enum CrateType {
    VOTE,
    GEM,
    SHARD;

    public BalanceStore store() {
        OpenCore plugin = OpenCore.getInstance();
        return switch (this) {
            case VOTE -> plugin.getVoteCredits().getStore();
            case GEM -> plugin.getGems().getStore();
            case SHARD -> plugin.getShards().getStore();
        };
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static CrateType byName(String name) {
        if (name == null) {
            return null;
        }
        String key = name.trim().toUpperCase(Locale.ROOT);
        // PLAY is config-version 3's name for GEM; vote and store plugins may still send it.
        if (key.equals("PLAY")) {
            return GEM;
        }
        try {
            return valueOf(key);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
