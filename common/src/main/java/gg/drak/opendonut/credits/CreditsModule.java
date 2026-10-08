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
 * {@code /creditshop} on chat tags, ranks and command packages, or on ranks and tags
 * gifted to other players with {@code /gift}.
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
    @Getter(AccessLevel.PACKAGE)
    private GiftStats gifts;

    @Override
    public void enable() {
        store = new BalanceStore("credits", 0, true);
        store.createTable();
        plugin.getLifecycle().register(store);
        shop = new CreditShop();
        shop.enable();
        requests = new PaymentRequests();
        plugin.registerListener(requests);
        gifts = new GiftStats();
        gifts.enable();
        new CreditsCommand();
        new CreditShopCommand();
        new CreditsEditorCommand();
        new GiftCommand();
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
