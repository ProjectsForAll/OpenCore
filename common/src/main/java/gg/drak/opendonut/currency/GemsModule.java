package gg.drak.opendonut.currency;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.economy.BalanceStore;
import gg.drak.opendonut.util.Numbers;
import java.util.UUID;
import lombok.Getter;

/**
 * Gems: a whole-number currency earned by time spent AFK ({@link AfkGemReward}) and spent on
 * gem crate tokens. It cannot be paid between players.
 */
public final class GemsModule implements Module {
    public static final String ADMIN = "opendonut.gems.admin";

    private final OpenDonut plugin = OpenDonut.getInstance();
    @Getter
    private BalanceStore store;
    private AfkGemReward afkReward;

    @Override
    public void enable() {
        // Gems were called play credits in config-version 3, and their balances kept that table name.
        plugin.getDatabase().renameTable("play_credits", "gems");
        store = new BalanceStore("gems", plugin.getConf().integer("gems.starting-balance", 0), true);
        store.createTable();
        afkReward = new AfkGemReward(this);
        // Registered before the store, so a gem earned in the final count on quit still
        // lands in the cached balance instead of a blocking database write.
        plugin.getLifecycle().register(afkReward);
        plugin.getLifecycle().register(store);
        afkReward.start();
        new CurrencyCommand("gems", "gems", this::getStore, "gems", ADMIN);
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

    public String format(double amount) {
        return Numbers.compact(amount);
    }
}
