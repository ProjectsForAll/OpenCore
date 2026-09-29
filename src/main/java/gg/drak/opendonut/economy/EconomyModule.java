package gg.drak.opendonut.economy;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.util.Numbers;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

/**
 * Money. With {@code economy.enabled} OpenDonut stores balances itself and registers as
 * the Vault economy; otherwise every money operation goes through whichever Vault
 * provider another plugin registered.
 */
public final class EconomyModule implements Module {
    private final DonutSMPCore plugin;
    private BalanceStore store;
    private Object provider;
    private boolean providing;
    private boolean vault;

    public EconomyModule(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        providing = plugin.conf().bool("economy.enabled", true);
        store = new BalanceStore(plugin.database(), "balances", plugin.conf().decimal("economy.starting-balance", 0), false);
        store.createTable();
        vault = VaultHook.present();
        if (providing) {
            plugin.lifecycle().register(store);
            if (vault) {
                provider = VaultHook.register(this, plugin);
            } else {
                plugin.getLogger().info("Vault is not installed; OpenDonut money works but other plugins cannot see it.");
            }
        }
        new BalanceCommand(plugin, this);
        new PayCommand(plugin, this);
        new EcoCommand(plugin, this);
        new BaltopCommand(plugin, this);
    }

    @Override
    public void disable() {
        if (provider != null) {
            VaultHook.unregister(provider);
        }
    }

    boolean isProviding() {
        return providing;
    }

    BalanceStore store() {
        return store;
    }

    String currencySingular() {
        return plugin.conf().string("economy.currency-name", "Dollar");
    }

    String currencyPlural() {
        return plugin.conf().string("economy.currency-name-plural", "Dollars");
    }

    /** Whether money works at all: OpenDonut's own store, or another Vault provider. */
    public boolean available() {
        return providing || (vault && VaultHook.hasExternal(provider));
    }

    /** Whether ranked balances ({@code /baltop}, leaderboards) can be read. */
    public boolean rankable() {
        return providing;
    }

    public double balance(OfflinePlayer player) {
        if (providing) {
            return store.get(player.getUniqueId());
        }
        return vault ? VaultHook.balance(provider, player) : 0;
    }

    public boolean has(OfflinePlayer player, double amount) {
        return balance(player) >= amount;
    }

    public boolean withdraw(OfflinePlayer player, double amount) {
        if (providing) {
            return store.withdraw(player.getUniqueId(), amount);
        }
        return vault && VaultHook.withdraw(provider, player, amount);
    }

    public boolean deposit(OfflinePlayer player, double amount) {
        if (providing) {
            return store.deposit(player.getUniqueId(), amount);
        }
        return vault && VaultHook.deposit(provider, player, amount);
    }

    public void set(OfflinePlayer player, double amount) {
        if (providing) {
            store.set(player.getUniqueId(), amount);
            return;
        }
        double current = balance(player);
        if (current > amount) {
            withdraw(player, current - amount);
        } else if (amount > current) {
            deposit(player, amount - current);
        }
    }

    public boolean transfer(OfflinePlayer from, OfflinePlayer to, double amount) {
        if (providing) {
            return store.transfer(from.getUniqueId(), to.getUniqueId(), amount);
        }
        if (!withdraw(from, amount)) {
            return false;
        }
        if (!deposit(to, amount)) {
            deposit(from, amount);
            return false;
        }
        return true;
    }

    public List<BalanceStore.Entry> top(int limit, int offset) {
        return providing ? store.top(limit, offset) : List.of();
    }

    public void reset(UUID uuid) {
        if (providing) {
            store.reset(uuid);
        } else {
            set(Bukkit.getOfflinePlayer(uuid), plugin.conf().decimal("economy.starting-balance", 0));
        }
    }

    public String format(double amount) {
        return Numbers.money(amount);
    }

}
