package gg.drak.opendonut.shards;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.economy.BalanceStore;
import gg.drak.opendonut.util.Numbers;
import java.util.UUID;

/** Shards: a whole-number secondary currency, separate from money and credits. */
public final class ShardsModule implements Module {
    private final DonutSMPCore plugin;
    private BalanceStore store;

    public ShardsModule(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        store = new BalanceStore(plugin.database(), "shards", plugin.conf().integer("shards.starting-balance", 0), true);
        store.createTable();
        plugin.lifecycle().register(store);
        new ShardsCommand(plugin, this);
    }

    public BalanceStore store() {
        return store;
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
