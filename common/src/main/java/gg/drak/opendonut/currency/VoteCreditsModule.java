package gg.drak.opendonut.currency;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.economy.BalanceStore;
import gg.drak.opendonut.util.Numbers;
import java.util.UUID;
import lombok.Getter;

/**
 * Vote credits: a whole-number currency spent in vote crates. OpenDonut does not listen
 * for votes itself; a vote plugin grants them with a reward command such as
 * {@code votecredits %player% add 1}. They cannot be paid between players.
 */
public final class VoteCreditsModule implements Module {
    public static final String ADMIN = "opendonut.votecredits.admin";

    private final OpenDonut plugin = OpenDonut.getInstance();
    @Getter
    private BalanceStore store;

    @Override
    public void enable() {
        store = new BalanceStore("vote_credits", plugin.getConf().integer("vote-credits.starting", 0), true);
        store.createTable();
        plugin.getLifecycle().register(store);
        new CurrencyCommand("votecredits", "vote-credits", this::getStore, "vote-credits", ADMIN);
    }

    public long balance(UUID uuid) {
        return (long) store.get(uuid);
    }

    public String format(double amount) {
        return Numbers.compact(amount);
    }
}
