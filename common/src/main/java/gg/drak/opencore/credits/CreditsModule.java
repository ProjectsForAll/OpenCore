package gg.drak.opencore.credits;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.economy.BalanceStore;
import gg.drak.opencore.tags.TagModule;
import gg.drak.opencore.util.Numbers;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;

/**
 * Credits: an admin-granted currency (usually bought on the web store) spent in
 * {@code /creditshop} on chat tags, ranks and command packages, or on ranks and tags
 * gifted to other players with {@code /gift}.
 */
public final class CreditsModule implements Module {
    private final OpenCore plugin = OpenCore.getInstance();
    @Getter(AccessLevel.PACKAGE)
    private final TagModule tags = OpenCore.getInstance().getTags();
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
