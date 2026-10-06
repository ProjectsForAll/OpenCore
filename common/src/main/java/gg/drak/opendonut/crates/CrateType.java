package gg.drak.opendonut.crates;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.economy.BalanceStore;
import java.util.Locale;

/**
 * What a crate charges in: vote credits for vote crates, and playtime or sharded crate
 * tokens (bought in {@code /crates} with play credits or shards) for play and shard crates.
 */
public enum CrateType {
    VOTE,
    PLAY,
    SHARD;

    public BalanceStore store() {
        OpenDonut plugin = OpenDonut.getInstance();
        return switch (this) {
            case VOTE -> plugin.getVoteCredits().getStore();
            case PLAY -> plugin.getCrates().getPlayTokens();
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
        try {
            return valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
