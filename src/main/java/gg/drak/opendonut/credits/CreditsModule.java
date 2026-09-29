package gg.drak.opendonut.credits;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.economy.BalanceStore;
import gg.drak.opendonut.tags.TagModule;
import gg.drak.opendonut.util.Numbers;
import java.util.UUID;

/**
 * Credits: an admin-granted currency (usually bought on the web store) spent in
 * {@code /creditshop} on chat tags and command packages.
 */
public final class CreditsModule implements Module {
    private final DonutSMPCore plugin;
    private final TagModule tags;
    private BalanceStore store;
    private CreditShop shop;
    private PaymentRequests requests;

    public CreditsModule(DonutSMPCore plugin, TagModule tags) {
        this.plugin = plugin;
        this.tags = tags;
    }

    @Override
    public void enable() {
        store = new BalanceStore(plugin.database(), "credits", 0, true);
        store.createTable();
        plugin.lifecycle().register(store);
        shop = new CreditShop(plugin, this, tags);
        shop.enable();
        requests = new PaymentRequests(plugin, this);
        plugin.registerListener(requests);
        new CreditsCommand(plugin, this);
        new CreditShopCommand(plugin, this);
        new CreditsEditorCommand(plugin, this);
    }

    public BalanceStore store() {
        return store;
    }

    CreditShop shop() {
        return shop;
    }

    PaymentRequests requests() {
        return requests;
    }

    TagModule tags() {
        return tags;
    }

    public long balance(UUID uuid) {
        return (long) store.get(uuid);
    }

    public String format(double amount) {
        return Numbers.compact(amount);
    }
}
