package gg.drak.opendonut.collections;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.config.DatabaseConfig;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import lombok.experimental.UtilityClass;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * {@code collections.yml}: tracking, level rewards, daily goals and the collection shop.
 * The on/off switch stays in {@code config.yml} as {@code features.collections-enabled}.
 *
 * <p>Installs from before this file kept these settings in {@code config.yml} under
 * {@code collections}. While {@code collections.yml} does not exist yet, {@link #extract}
 * copies them over and cuts the block out of {@code config.yml}.
 */
@UtilityClass
public class CollectionsConfig {
    public static final String FILE = "collections.yml";
    private static final String TRIM_SUFFIX = "_ARMOR_TRIM_SMITHING_TEMPLATE";
    /** Lists of entries an admin may have removed; they replace the bundled lists whole. */
    private static final List<String> REPLACED = List.of("daily.pool", "shop.items");

    /** The loaded file; missing keys read the bundled values. */
    public static YamlConfiguration yaml() {
        return OpenDonut.getInstance().getFiles().get(FILE);
    }

    /** Moves the {@code collections} section out of an older {@code config.yml}, before anything reads it. */
    public static void migrate() {
        OpenDonut plugin = OpenDonut.getInstance();
        try {
            if (extract(plugin.getDataFolder(), plugin::getResource)) {
                plugin.logInfo("Moved the collections settings from config.yml into " + FILE + ".");
            }
        } catch (IOException exception) {
            plugin.logSevere("Could not move the collections settings from config.yml into " + FILE
                    + "; check both files.", exception);
        }
    }

    /**
     * Writes a new {@code collections.yml} from the bundled copy with the values of
     * {@code config.yml}'s {@code collections} section, then removes that section.
     * Armor trims still at their old default price take the bundled one.
     *
     * @return whether anything was moved; false when the file already exists or
     *     {@code config.yml} has no {@code collections} section
     */
    static boolean extract(File dataFolder, Function<String, InputStream> resources) throws IOException {
        File target = new File(dataFolder, FILE);
        File config = new File(dataFolder, "config.yml");
        if (target.exists() || !config.isFile()) {
            return false;
        }
        ConfigurationSection source = YamlConfiguration.loadConfiguration(config).getConfigurationSection("collections");
        if (source == null) {
            return false;
        }
        String bundledText = "";
        try (InputStream bundled = resources.apply(FILE)) {
            if (bundled != null) {
                bundledText = new String(bundled.readAllBytes(), StandardCharsets.UTF_8);
            }
        }
        YamlConfiguration out = new YamlConfiguration();
        YamlConfiguration shipped = new YamlConfiguration();
        try {
            out.loadFromString(bundledText);
            shipped.loadFromString(bundledText);
        } catch (InvalidConfigurationException exception) {
            throw new IOException("The bundled " + FILE + " is not valid YAML", exception);
        }
        for (String path : REPLACED) {
            if (source.isConfigurationSection(path)) {
                List<String> comments = out.getComments(path);
                out.set(path, null);
                out.createSection(path);
                out.setComments(path, comments);
            }
        }
        for (String key : source.getKeys(true)) {
            if (!source.isConfigurationSection(key)) {
                out.set(key, source.get(key));
            }
        }
        doubleOldTrimPrices(out.getConfigurationSection("shop.items"), shipped.getConfigurationSection("shop.items"));
        out.save(target);

        String text = Files.readString(config.toPath(), StandardCharsets.UTF_8);
        String newline = text.contains("\r\n") ? "\r\n" : "\n";
        List<String> lines = new ArrayList<>(Arrays.asList(text.split("\r?\n", -1)));
        DatabaseConfig.cut(lines, "collections");
        Files.writeString(config.toPath(), String.join(newline, lines), StandardCharsets.UTF_8);
        return true;
    }

    /**
     * Gives each armor trim still at half its bundled price the bundled price. Trims shipped
     * in {@code config.yml} at half what {@code collections.yml} charges, so an unchanged
     * price there is the old default, not an admin's choice.
     */
    private static void doubleOldTrimPrices(ConfigurationSection items, ConfigurationSection shipped) {
        if (items == null || shipped == null) {
            return;
        }
        for (String id : items.getKeys(false)) {
            String material = items.getString(id + ".material", "");
            long price = shipped.getLong(id + ".price", 0L);
            if (price > 0 && material.toUpperCase(Locale.ROOT).endsWith(TRIM_SUFFIX)
                    && material.equalsIgnoreCase(shipped.getString(id + ".material", ""))
                    && items.getLong(id + ".price", 0L) * 2 == price) {
                items.set(id + ".price", price);
            }
        }
    }
}
