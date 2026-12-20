package gg.drak.opencore.currency;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.economy.BalanceStore;
import gg.drak.opencore.util.Numbers;
import java.util.UUID;
import lombok.Getter;

/**
 * Vote credits: a whole-number currency spent in vote crates. Votes grant them through a
 * {@code VOTE_TOKENS} reward in {@code voting.yml}, or another vote plugin does with a reward
 * command such as {@code votecredits %player% add 1}. They cannot be paid between players.
 */
public final class VoteCreditsModule implements Module {
    public static final String ADMIN = "opencore.commands.votecredits.admin";

    private final OpenCore plugin = OpenCore.getInstance();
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
