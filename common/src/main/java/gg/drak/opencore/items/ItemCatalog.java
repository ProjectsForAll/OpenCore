package gg.drak.opencore.items;

import gg.drak.opencore.OpenCore;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.experimental.UtilityClass;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;

/**
 * Every item that can be given, for {@code /i} and {@code /give}. Reads are answered from a
 * cached list, and {@link #refresh()} rebuilds that list off the main thread.
 *
 * <p>Hybrid servers (Youer, Mohist) add a {@link Material} for each modded item at runtime,
 * named {@code CREATE_BRASS_INGOT} with the key {@code create:brass_ingot}. Modded items go
 * by their key here and vanilla ones by their plain name.
 */
@UtilityClass
public class ItemCatalog {
    private static final AtomicBoolean REFRESHING = new AtomicBoolean();
    private static volatile Snapshot snapshot;

    /**
     * @param ids    every item id, sorted
     * @param lookup lowercase ids and {@link Material} names to their material
     */
    private record Snapshot(List<String> ids, Map<String, Material> lookup) {
    }

    /** Rebuilds the list in the background; does nothing while a rebuild is already running. */
    public static void refresh() {
        if (!REFRESHING.compareAndSet(false, true)) {
            return;
        }
        CompletableFuture.runAsync(() -> {
            try {
                snapshot = scan();
            } catch (Throwable throwable) {
                OpenCore.getInstance().logWarning("Could not refresh the item list: " + throwable);
            } finally {
                REFRESHING.set(false);
            }
        });
    }

    /** The cached ids that match what was typed so far. */
    public static List<String> complete(String typed) {
        return matching(current().ids(), typed);
    }

    /** The item called {@code name} (an id, with or without {@code minecraft:}, or a material name), or null. */
    public static Material find(String name) {
        String key = name.toLowerCase(Locale.ROOT);
        if (key.startsWith("minecraft:")) {
            key = key.substring("minecraft:".length());
        }
        return current().lookup().get(key);
    }

    /** {@code brass_ingot} for vanilla items, {@code create:brass_ingot} for modded ones. */
    public static String id(Material material) {
        NamespacedKey key = material.getKey();
        return isVanilla(key) ? key.getKey() : key.toString();
    }

    /** Ids starting with {@code typed}, or whose part after the mod's namespace does. */
    static List<String> matching(List<String> ids, String typed) {
        String prefix = typed.toLowerCase(Locale.ROOT);
        if (prefix.startsWith("minecraft:")) {
            String rest = prefix.substring("minecraft:".length());
            return ids.stream().filter(id -> id.indexOf(':') < 0 && id.startsWith(rest)).map(id -> "minecraft:" + id).toList();
        }
        return ids.stream().filter(id -> id.startsWith(prefix) || id.startsWith(prefix, id.indexOf(':') + 1)).toList();
    }

    private static Snapshot current() {
        Snapshot cached = snapshot;
        if (cached == null) {
            cached = scan();
            snapshot = cached;
        }
        return cached;
    }

    private static Snapshot scan() {
        ModdedItems modded = ModdedItems.create();
        List<String> ids = new ArrayList<>();
        Map<String, Material> lookup = new HashMap<>();
        for (Material material : Material.values()) {
            // A modded constant can make Material's own switch-based checks throw, which
            // must cost at most that one item.
            try {
                if (material.isLegacy() || !(isVanilla(material.getKey()) ? isVanillaItem(material) : modded.contains(material))) {
                    continue;
                }
                String id = id(material);
                ids.add(id);
                lookup.put(id, material);
                lookup.putIfAbsent(material.name().toLowerCase(Locale.ROOT), material);
            } catch (RuntimeException | LinkageError ignored) {
                // Not usable as an item.
            }
        }
        Collections.sort(ids);
        return new Snapshot(List.copyOf(ids), Map.copyOf(lookup));
    }

    private static boolean isVanilla(NamespacedKey key) {
        return NamespacedKey.MINECRAFT.equals(key.getNamespace());
    }

    private static boolean isVanillaItem(Material material) {
        return material.isItem() && !material.isAir();
    }

    /**
     * Tells modded items from modded blocks without an item form, which Mohist's
     * {@link Material#isItem()} also reports as items. CraftBukkit's {@code getItem} has the
     * answer: null or the air item for a material without one.
     */
    private record ModdedItems(Object unsafe, Method getItem, Object air) {
        static ModdedItems create() {
            try {
                Object unsafe = Bukkit.getUnsafe();
                Method getItem = unsafe.getClass().getMethod("getItem", Material.class);
                return new ModdedItems(unsafe, getItem, getItem.invoke(unsafe, Material.AIR));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError exception) {
                return new ModdedItems(null, null, null);
            }
        }

        boolean contains(Material material) {
            if (getItem == null) {
                return material.isItem();
            }
            try {
                Object item = getItem.invoke(unsafe, material);
                return item != null && item != air;
            } catch (ReflectiveOperationException exception) {
                return false;
            }
        }
    }
}
