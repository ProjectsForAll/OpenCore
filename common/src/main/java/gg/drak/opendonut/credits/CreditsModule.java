package gg.drak.opendonut.credits;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.economy.BalanceStore;
import gg.drak.opendonut.tags.TagModule;
import gg.drak.opendonut.util.Numbers;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;

/**
 * Credits: an admin-granted currency (usually bought on the web store) spent in
 * {@code /creditshop} on chat tags and command packages.
 */
public final class CreditsModule implements Module {
    private final OpenDonut plugin = OpenDonut.getInstance();
    @Getter(AccessLevel.PACKAGE)
    private final TagModule tags = OpenDonut.getInstance().getTags();
    @Getter
    private BalanceStore store;
    @Getter(AccessLevel.PACKAGE)
    private CreditShop shop;
    @Getter(AccessLevel.PACKAGE)
    private PaymentRequests requests;

    @Override
    public void enable() {
        store = new BalanceStore("credits", 0, true);
        store.createTable();
        plugin.getLifecycle().register(store);
        shop = new CreditShop();
        shop.enable();
        requests = new PaymentRequests();
        plugin.registerListener(requests);
        new CreditsCommand();
        new CreditShopCommand();
        new CreditsEditorCommand();
    }

    @Override
    public void reloadStoredData() {
        shop.load();
    }

    public long balance(UUID uuid) {
        return (long) store.get(uuid);
    }

    public String format(double amount) {
        return Numbers.compact(amount);
    }
}
