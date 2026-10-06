package gg.drak.opendonut.items;

import gg.drak.opendonut.OpenDonut;
import host.plas.bou.items.ItemFactory;
import host.plas.bou.items.retrievables.RetrievableItem;
import host.plas.bou.items.retrievables.RetrievableKey;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * OpenDonut's entries in BOU's {@link ItemFactory}, keyed {@code opendonut:<id>}, so other
 * plugins and BOU's item commands can hand out OpenDonut's custom items. Every custom item
 * OpenDonut makes is registered here by the module that owns it, and all of them are
 * unregistered when the plugin disables.
 */
public final class CustomItems {
    private static final Set<RetrievableKey> REGISTERED = ConcurrentHashMap.newKeySet();

    private CustomItems() {
    }

    /** Registers {@code item} as {@code opendonut:<id>}; each call builds a fresh stack. */
    public static void register(String id, RetrievableItem item) {
        RetrievableKey key = RetrievableKey.of(OpenDonut.getInstance(), id);
        ItemFactory.registerFactory(key, item);
        REGISTERED.add(key);
    }

    public static void unregisterAll() {
        for (RetrievableKey key : REGISTERED) {
            ItemFactory.unregisterFactory(key);
        }
        REGISTERED.clear();
    }
}
