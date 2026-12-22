package gg.drak.opencore.config;

import lombok.experimental.UtilityClass;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Reads values from menu layouts so that a key missing from the server's file gives the
 * bundled layout's value, and the code's fallback only when the bundled layout has none.
 *
 * <p>Bukkit's {@code getString(path, fallback)} returns the fallback without looking at the
 * bundled defaults. For a section the server's file lacks, Bukkit hands out an empty stand-in
 * whose single-argument getters do read them, so the two-argument form would blank an item's
 * name while its slot, material and lore still show.
 */
@UtilityClass
public class Layouts {
    public static String text(ConfigurationSection section, String path, String fallback) {
        String value = section.getString(path);
        return value == null ? fallback : value;
    }

    public static int number(ConfigurationSection section, String path, int fallback) {
        return section.contains(path) ? section.getInt(path) : fallback;
    }

    public static boolean flag(ConfigurationSection section, String path, boolean fallback) {
        return section.contains(path) ? section.getBoolean(path) : fallback;
    }
}
