package gg.drak.opendonut.shards;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;

/** Players earn shards for time spent online, or only AFK time ({@link AfkShardReward}); staff can also grant them. */
public final class AfkShardsModule implements Module {
    private final OpenDonut plugin = OpenDonut.getInstance();
    private AfkShardReward afkReward;

    @Override
    public void enable() {
        afkReward = new AfkShardReward();
        // Ahead of the shard balances, so shards earned in the final count on quit still
        // land in the cached balance before it is saved.
        plugin.getLifecycle().registerFirst(afkReward);
        afkReward.start();
    }

    @Override
    public void disable() {
        if (afkReward != null) {
            afkReward.stop();
        }
    }
}
