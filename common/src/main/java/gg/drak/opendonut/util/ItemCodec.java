package gg.drak.opendonut.util;

import java.util.Base64;
import java.util.Collection;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.bukkit.inventory.ItemStack;

/**
 * Stores item stacks as Base64 text through Paper's versioned item serializer, which
 * upgrades old data when the server moves to a newer Minecraft version.
 */
@UtilityClass
public class ItemCodec {
    /** Encodes {@code items}; null and air entries keep their position. */
    public static String encode(ItemStack[] items) {
        ItemStack[] copy = new ItemStack[items.length];
        for (int i = 0; i < items.length; i++) {
            copy[i] = items[i] == null ? ItemStack.empty() : items[i];
        }
        return Base64.getEncoder().encodeToString(ItemStack.serializeItemsAsBytes(copy));
    }

    public static String encode(Collection<ItemStack> items) {
        return encode(items.toArray(new ItemStack[0]));
    }

    /** Decodes {@code data}, padding or trimming to {@code size} slots; air becomes null. */
    public static ItemStack[] decode(String data, int size) {
        ItemStack[] out = new ItemStack[size];
        if (data == null || data.isBlank()) {
            return out;
        }
        ItemStack[] decoded = ItemStack.deserializeItemsFromBytes(Base64.getDecoder().decode(data));
        for (int i = 0; i < Math.min(size, decoded.length); i++) {
            ItemStack item = decoded[i];
            out[i] = item == null || item.isEmpty() ? null : item;
        }
        return out;
    }

    public static ItemStack[] decode(String data) {
        if (data == null || data.isBlank()) {
            return new ItemStack[0];
        }
        return decode(data, ItemStack.deserializeItemsFromBytes(Base64.getDecoder().decode(data)).length);
    }

    public static String encodeOne(ItemStack item) {
        return Base64.getEncoder().encodeToString(item.serializeAsBytes());
    }

    public static ItemStack decodeOne(String data) {
        return ItemStack.deserializeBytes(Base64.getDecoder().decode(data));
    }

    public static boolean isEmpty(ItemStack[] items) {
        for (ItemStack item : items) {
            if (item != null && !item.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public static List<ItemStack> nonEmpty(ItemStack[] items) {
        return java.util.Arrays.stream(items).filter(item -> item != null && !item.isEmpty()).toList();
    }
}
