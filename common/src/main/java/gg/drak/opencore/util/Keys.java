package gg.drak.opencore.util;

import lombok.experimental.UtilityClass;
import org.bukkit.NamespacedKey;

/**
 * Keys for the data OpenCore stores on items, blocks and chunks.
 *
 * <p>The namespace is fixed rather than taken from the plugin's name: the plugin shipped as
 * OpenDonut, and every key already written into worlds and player inventories uses the
 * {@code opendonut} namespace. A key in any other namespace would not find that data.
 */
@UtilityClass
public class Keys {
    public static final String NAMESPACE = "opendonut";

    @SuppressWarnings("deprecation")
    public static NamespacedKey of(String key) {
        return new NamespacedKey(NAMESPACE, key);
    }
}
