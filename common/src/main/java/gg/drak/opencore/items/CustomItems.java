package gg.drak.opencore.items;

import gg.drak.opencore.OpenCore;
import host.plas.bou.items.ItemFactory;
import host.plas.bou.items.retrievables.RetrievableItem;
import host.plas.bou.items.retrievables.RetrievableKey;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * OpenCore's entries in BOU's {@link ItemFactory}, keyed {@code opencore:<id>}, so other
 * plugins and BOU's item commands can hand out OpenCore's custom items. Every custom item
 * OpenCore makes is registered here by the module that owns it, and all of them are
 * unregistered when the plugin disables.
 */
public final class CustomItems {
    private static final Set<RetrievableKey> REGISTERED = ConcurrentHashMap.newKeySet();

    private CustomItems() {
    }

    /** Registers {@code item} as {@code opencore:<id>}; each call builds a fresh stack. */
    public static void register(String id, RetrievableItem item) {
        RetrievableKey key = RetrievableKey.of(OpenCore.getInstance(), id);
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
