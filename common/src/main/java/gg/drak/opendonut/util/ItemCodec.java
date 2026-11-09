package gg.drak.opendonut.util;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

/**
 * Stores item stacks as Base64 text.
 *
 * <p>On Paper the bytes come from Paper's versioned item serializer, which upgrades old
 * data when the server moves to a newer Minecraft version. Servers without it (Spigot and
 * Forge hybrids) use Bukkit's object streams instead. Decoding tells the two apart by the
 * Java serialization header that Bukkit's streams start with, so either server reads the
 * other's data as long as it has the matching serializer.
 */
@UtilityClass
public class ItemCodec {
    private static final Method SERIALIZE_ITEMS = Compat.method(ItemStack.class, "serializeItemsAsBytes", ItemStack[].class);
    private static final Method DESERIALIZE_ITEMS = Compat.method(ItemStack.class, "deserializeItemsFromBytes", byte[].class);
    private static final Method SERIALIZE_ONE = Compat.method(ItemStack.class, "serializeAsBytes");
    private static final Method DESERIALIZE_ONE = Compat.method(ItemStack.class, "deserializeBytes", byte[].class);

    /** Encodes {@code items}; null and air entries keep their position. */
    public static String encode(ItemStack[] items) {
        if (SERIALIZE_ITEMS != null) {
            ItemStack[] copy = new ItemStack[items.length];
            for (int i = 0; i < items.length; i++) {
                copy[i] = items[i] == null ? new ItemStack(Material.AIR) : items[i];
            }
            return Base64.getEncoder().encodeToString((byte[]) invoke(SERIALIZE_ITEMS, null, (Object) copy));
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (BukkitObjectOutputStream out = new BukkitObjectOutputStream(bytes)) {
            out.writeInt(items.length);
            for (ItemStack item : items) {
                out.writeObject(Compat.isEmpty(item) ? null : item);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Could not encode items", exception);
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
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
        ItemStack[] decoded = decodeAll(Base64.getDecoder().decode(data));
        for (int i = 0; i < Math.min(size, decoded.length); i++) {
            ItemStack item = decoded[i];
            out[i] = Compat.isEmpty(item) ? null : item;
        }
        return out;
    }

    public static ItemStack[] decode(String data) {
        if (data == null || data.isBlank()) {
            return new ItemStack[0];
        }
        return decode(data, decodeAll(Base64.getDecoder().decode(data)).length);
    }

    private static ItemStack[] decodeAll(byte[] bytes) {
        if (bukkitStream(bytes)) {
            try (BukkitObjectInputStream in = new BukkitObjectInputStream(new ByteArrayInputStream(bytes))) {
                ItemStack[] items = new ItemStack[in.readInt()];
                for (int i = 0; i < items.length; i++) {
                    items[i] = (ItemStack) in.readObject();
                }
                return items;
            } catch (IOException | ClassNotFoundException exception) {
                throw new IllegalStateException("Could not decode items", exception);
            }
        }
        return (ItemStack[]) invoke(requirePaper(DESERIALIZE_ITEMS), null, (Object) bytes);
    }

    public static String encodeOne(ItemStack item) {
        if (SERIALIZE_ONE != null) {
            return Base64.getEncoder().encodeToString((byte[]) invoke(SERIALIZE_ONE, item));
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (BukkitObjectOutputStream out = new BukkitObjectOutputStream(bytes)) {
            out.writeObject(item);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not encode an item", exception);
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    public static ItemStack decodeOne(String data) {
        return decodeOne(Base64.getDecoder().decode(data));
    }

    /** Decodes one item from raw bytes in either format. */
    public static ItemStack decodeOne(byte[] bytes) {
        if (bukkitStream(bytes)) {
            try (BukkitObjectInputStream in = new BukkitObjectInputStream(new ByteArrayInputStream(bytes))) {
                return (ItemStack) in.readObject();
            } catch (IOException | ClassNotFoundException exception) {
                throw new IllegalStateException("Could not decode an item", exception);
            }
        }
        return (ItemStack) invoke(requirePaper(DESERIALIZE_ONE), null, (Object) bytes);
    }

    public static boolean isEmpty(ItemStack[] items) {
        for (ItemStack item : items) {
            if (!Compat.isEmpty(item)) {
                return false;
            }
        }
        return true;
    }

    public static List<ItemStack> nonEmpty(ItemStack[] items) {
        return java.util.Arrays.stream(items).filter(item -> !Compat.isEmpty(item)).toList();
    }

    /** Java object streams, which Bukkit's are, open with the bytes {@code AC ED}. */
    private static boolean bukkitStream(byte[] bytes) {
        return bytes.length >= 2 && (bytes[0] & 0xFF) == 0xAC && (bytes[1] & 0xFF) == 0xED;
    }

    private static Method requirePaper(Method method) {
        if (method == null) {
            throw new IllegalStateException("These items were saved by a Paper server and can only be read on Paper");
        }
        return method;
    }

    private static Object invoke(Method method, Object target, Object... args) {
        try {
            return method.invoke(target, args);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not convert items", exception.getCause() != null ? exception.getCause() : exception);
        }
    }
}
