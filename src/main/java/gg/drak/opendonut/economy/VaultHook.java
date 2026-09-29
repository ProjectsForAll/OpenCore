package gg.drak.opendonut.economy;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicePriority;

/**
 * Every reference to Vault's classes. Kept apart from {@link EconomyModule} so the JVM
 * never has to load Vault types on a server without Vault; callers check
 * {@link #present()} first.
 */
final class VaultHook {
    private VaultHook() {
    }

    static boolean present() {
        return Bukkit.getPluginManager().getPlugin("Vault") != null;
    }

    static Object register(EconomyModule module, Plugin plugin) {
        VaultEconomy provider = new VaultEconomy(module);
        Bukkit.getServicesManager().register(Economy.class, provider, plugin, ServicePriority.Normal);
        return provider;
    }

    static void unregister(Object provider) {
        if (provider instanceof Economy economy) {
            Bukkit.getServicesManager().unregister(Economy.class, economy);
        }
    }

    /** Another plugin's economy, or null when there is none (or only OpenDonut's). */
    static boolean hasExternal(Object own) {
        return external(own) != null;
    }

    static double balance(Object own, OfflinePlayer player) {
        Economy economy = external(own);
        return economy == null ? 0 : economy.getBalance(player);
    }

    static boolean withdraw(Object own, OfflinePlayer player, double amount) {
        Economy economy = external(own);
        return economy != null && economy.withdrawPlayer(player, amount).transactionSuccess();
    }

    static boolean deposit(Object own, OfflinePlayer player, double amount) {
        Economy economy = external(own);
        return economy != null && economy.depositPlayer(player, amount).transactionSuccess();
    }

    private static Economy external(Object own) {
        RegisteredServiceProvider<Economy> registration = Bukkit.getServicesManager().getRegistration(Economy.class);
        if (registration == null || registration.getProvider() == own) {
            return null;
        }
        return registration.getProvider();
    }
}
