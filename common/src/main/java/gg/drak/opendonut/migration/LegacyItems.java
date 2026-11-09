package gg.drak.opendonut.migration;

import gg.drak.opendonut.util.Compat;
import gg.drak.opendonut.util.ItemCodec;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;

/**
 * Decoders for the item formats OpenDonut 2.x stored. Paper upgrades item data from older
 * game versions as it deserializes, so decoded stacks are current.
 */
@UtilityClass
class LegacyItems {
    /**
     * Base64 of a {@link BukkitObjectInputStream}: an int count, then one object per slot.
     * Used by {@code donut_enderchest} and {@code crossserver_inventory}.
     */
    @SuppressWarnings("deprecation")
    ItemStack[] bukkitArray(String data) throws IOException, ClassNotFoundException {
        if (data == null || data.isBlank()) {
            return new ItemStack[0];
        }
        try (BukkitObjectInputStream input = new BukkitObjectInputStream(
                new ByteArrayInputStream(Base64.getDecoder().decode(data.replaceAll("\\s", ""))))) {
            int size = input.readInt();
            ItemStack[] items = new ItemStack[size];
            for (int i = 0; i < size; i++) {
                items[i] = clean((ItemStack) input.readObject());
            }
            return items;
        }
    }

    /**
     * Base64 of an int count, then per slot an int length and that many
     * {@link ItemStack#serializeAsBytes()} bytes (length 0 is an empty slot). Used by the
     * staff inventory and ender chest caches.
     */
    ItemStack[] lengthPrefixedArray(String data) throws IOException {
        if (data == null || data.isBlank()) {
            return new ItemStack[0];
        }
        try (DataInputStream input = stream(data)) {
            return readArray(input).toArray(new ItemStack[0]);
        }
    }

    /** One length-prefixed item without a count, as the staff inventory cache stores the off hand. */
    ItemStack lengthPrefixedItem(String data) throws IOException {
        if (data == null || data.isBlank()) {
            return null;
        }
        try (DataInputStream input = stream(data)) {
            return readItem(input);
        }
    }

    /** A 2.x inventory backup: contents, armour (boots first), off hand, then XP. */
    record Snapshot(List<ItemStack> contents, List<ItemStack> armor, ItemStack offHand, int level) {
    }

    Snapshot snapshot(String data) throws IOException {
        try (DataInputStream input = stream(data)) {
            List<ItemStack> contents = readArray(input);
            List<ItemStack> armor = readArray(input);
            ItemStack offHand = readItem(input);
            int level = input.readInt();
            return new Snapshot(contents, armor, offHand, level);
        }
    }

    private DataInputStream stream(String data) {
        return new DataInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(data.replaceAll("\\s", ""))));
    }

    private List<ItemStack> readArray(DataInputStream input) throws IOException {
        int size = input.readInt();
        List<ItemStack> items = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            items.add(readItem(input));
        }
        return items;
    }

    private ItemStack readItem(DataInputStream input) throws IOException {
        int length = input.readInt();
        if (length <= 0) {
            return null;
        }
        return clean(ItemCodec.decodeOne(input.readNBytes(length)));
    }

    private ItemStack clean(ItemStack item) {
        return item == null || Compat.isEmpty(item) ? null : item;
    }

    /** {@code items[from..from+count)} copied into {@code target} starting at {@code at}. */
    void copy(List<ItemStack> items, int from, ItemStack[] target, int at, int count) {
        for (int i = 0; i < count && from + i < items.size() && at + i < target.length; i++) {
            target[at + i] = items.get(from + i);
        }
    }
}
