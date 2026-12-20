package gg.drak.opencore.votes;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.economy.BalanceStore;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.bukkit.entity.Player;

/** The currencies a {@code VALUE} vote reward can pay. */
@RequiredArgsConstructor
enum VoteCurrency {
    /** Vote credits, the currency of vote crates. */
    VOTE_TOKENS("vote-credits"),
    MONEY("economy"),
    SHARDS("shards"),
    GEMS("gems"),
    CREDITS("credits");

    private final String feature;

    /** The currency written as {@code name} in any case, or null. */
    static VoteCurrency parse(String name) {
        if (name == null) {
            return null;
        }
        String key = name.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        if (key.equals("VOTE_CREDITS")) {
            return VOTE_TOKENS;
        }
        for (VoteCurrency currency : values()) {
            if (currency.name().equals(key)) {
                return currency;
            }
        }
        return null;
    }

    /** False when the currency is switched off or the amount rounds down to nothing. */
    boolean deposit(Player player, double amount) {
        OpenCore plugin = OpenCore.getInstance();
        if (!plugin.getConf().feature(feature)) {
            return false;
        }
        if (this == MONEY) {
            return plugin.getEconomy().deposit(player, amount);
        }
        BalanceStore store = switch (this) {
            case VOTE_TOKENS -> plugin.getVoteCredits().getStore();
            case SHARDS -> plugin.getShards().getStore();
            case GEMS -> plugin.getGems().getStore();
            case CREDITS -> plugin.getCredits().getStore();
            case MONEY -> throw new IllegalStateException();
        };
        return store.deposit(player.getUniqueId(), amount);
    }
}
