package gg.drak.opendonut.shards;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.currency.CurrencyCommand;
import gg.drak.opendonut.economy.BalanceStore;
import gg.drak.opendonut.util.Numbers;
import java.util.UUID;
import lombok.Getter;

/**
 * Shards: a whole-number secondary currency, separate from money and credits, earned by
 * playtime. It cannot be paid between players.
 */
public final class ShardsModule implements Module {
    public static final String ADMIN = "donutsmpcore.shards.admin";

    private final OpenDonut plugin = OpenDonut.getInstance();
    @Getter
    private BalanceStore store;

    @Override
    public void enable() {
        store = new BalanceStore("shards", plugin.getConf().integer("shards.starting-balance", 0), true);
        store.createTable();
        plugin.getLifecycle().register(store);
        new CurrencyCommand("shards", "shards", this::getStore, "shards", ADMIN);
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
