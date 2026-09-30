package gg.drak.opendonut.crates;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.economy.BalanceStore;
import java.util.Locale;

/** What a crate charges in: vote credits, play credits or shards. */
public enum CrateType {
    VOTE,
    PLAY,
    SHARD;

    public BalanceStore store() {
        OpenDonut plugin = OpenDonut.getInstance();
        return switch (this) {
            case VOTE -> plugin.getVoteCredits().getStore();
            case PLAY -> plugin.getPlayCredits().getStore();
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
        try {
            return valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
