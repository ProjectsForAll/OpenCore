package gg.drak.opendonut.shards;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.economy.BalanceStore;
import gg.drak.opendonut.util.Numbers;
import java.util.UUID;
import lombok.Getter;

/**
 * Shards: a whole-number secondary currency, separate from money and credits. Players earn
 * them only by being AFK ({@link AfkShardReward}); staff can also grant them.
 */
public final class ShardsModule implements Module {
    private final OpenDonut plugin = OpenDonut.getInstance();
    @Getter
    private BalanceStore store;
    private AfkShardReward afkReward;

    @Override
    public void enable() {
        store = new BalanceStore("shards", plugin.getConf().integer("shards.starting-balance", 0), true);
        store.createTable();
        afkReward = new AfkShardReward();
        // Registered before the store, so shards earned in the final count on quit still
        // land in the cached balance.
        plugin.getLifecycle().register(afkReward);
        plugin.getLifecycle().register(store);
        afkReward.start();
        new ShardsCommand();
    }

    @Override
    public void disable() {
        if (afkReward != null) {
            afkReward.stop();
        }
    }

    public long balance(UUID uuid) {
        return (long) store.get(uuid);
    }

    public boolean give(UUID uuid, long amount) {
        return store.deposit(uuid, amount);
    }

    public boolean take(UUID uuid, long amount) {
        return store.withdraw(uuid, amount);
    }

    public String format(double amount) {
        return Numbers.compact(amount);
    }
}
