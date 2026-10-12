package gg.drak.opendonut.crates;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.economy.BalanceStore;
import java.util.Locale;

/**
 * What a crate charges in: vote credits for vote crates, and gem or sharded crate tokens
 * (bought in {@code /crates} with gems or shards) for gem and shard crates.
 */
public enum CrateType {
    VOTE,
    GEM,
    SHARD;

    public BalanceStore store() {
        OpenDonut plugin = OpenDonut.getInstance();
        return switch (this) {
            case VOTE -> plugin.getVoteCredits().getStore();
            case GEM -> plugin.getCrates().getGemTokens();
            case SHARD -> plugin.getCrates().getShardTokens();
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
