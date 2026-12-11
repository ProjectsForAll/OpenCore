package gg.drak.opencore.config;

import gg.drak.opencore.OpenCore;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * {@code features.yml}: the on/off switch of every feature, as a tree under {@code features}.
 * Each feature has an {@code enabled} key and may hold sub-features with their own:
 *
 * <pre>
 * features:
 *   rtp:
 *     enabled: true
 *     overworld:
 *       enabled: true
 * </pre>
 *
 * <p>A feature is named by its dotted path ({@code rtp.overworld}) and is on only while it
 * and every feature above it are on. A switch missing from both the file and the bundled copy
 * counts as on.
 *
 * <p>Installs from before this file kept flat {@code features.<name>-enabled} keys in
 * {@code config.yml}. While {@code features.yml} does not exist yet, {@link #extract} turns
 * them into the tree and cuts the {@code features} block out of {@code config.yml}.
 */
public final class FeaturesConfig {
    public static final String FILE = "features.yml";
    public static final String ROOT = "features";

    /** Flat {@code config.yml} keys whose feature is not simply the key without {@code -enabled}. */
    private static final Map<String, String> FLAT_NAMES = Map.of(
            "rtp-overworld-enabled", "rtp.overworld",
            "rtp-nether-enabled", "rtp.nether",
            "rtp-end-enabled", "rtp.end",
            "rtp-zone-enabled", "rtp.zone",
            "leaderboard-ranks-enabled", "leaderboards.ranks",
            "hologram-transparent-background-enabled", "hologram-transparent-background",
            "bat-phantom-membrane-drops", "bat-phantom-membrane-drops");

    private final YamlFile file;

    /** Loads the file, first moving the switches out of an older {@code config.yml}. */
    public FeaturesConfig() {
        OpenCore plugin = OpenCore.getInstance();
        try {
            if (extract(plugin.getDataFolder(), plugin::getResource)) {
                plugin.logInfo("Moved the feature switches from config.yml into " + FILE + ".");
            }
        } catch (IOException exception) {
            plugin.logSevere("Could not move the feature switches from config.yml into " + FILE
                    + "; check both files.", exception);
        }
        this.file = new YamlFile(FILE, true);
    }

    public void reload() {
        file.reload();
    }

    public void save() {
        file.save();
    }

    /** Whether {@code name} and every feature above it are on. */
    public boolean enabled(String name) {
        String path = ROOT;
        for (String part : name.split("\\.")) {
            path += "." + part;
            if (!switchAt(path)) {
                return false;
            }
        }
        return true;
    }

    /** The feature's own switch, ignoring the features above it. */
    public boolean own(String name) {
        return switchAt(ROOT + "." + name);
    }

    public void set(String name, boolean enabled) {
        file.getYaml().set(ROOT + "." + name + ".enabled", enabled);
        file.save();
    }

    /** Every feature in the file, as dotted names, parents ahead of their sub-features. */
    public List<String> names() {
        List<String> out = new ArrayList<>();
        ConfigurationSection root = file.getYaml().getConfigurationSection(ROOT);
        if (root != null) {
            collect(root, "", out);
        }
        return out;
    }

    private static void collect(ConfigurationSection section, String prefix, List<String> out) {
        for (String key : section.getKeys(false)) {
            ConfigurationSection child = section.getConfigurationSection(key);
            if (child == null) {
                continue;
            }
            String name = prefix + key;
            if (child.isBoolean("enabled")) {
                out.add(name);
            }
            collect(child, name + ".", out);
        }
    }

    /**
     * {@code <path>.enabled}. {@code contains} and the no-fallback {@code getBoolean} both
     * consult the bundled defaults, so a switch that ships off stays off when the server's
     * file lacks it.
     */
    private boolean switchAt(String path) {
        YamlConfiguration yaml = file.getYaml();
        String key = path + ".enabled";
        return !yaml.contains(key) || yaml.getBoolean(key);
    }

    /** The feature a flat {@code config.yml} key switched. */
    static String featureOf(String flatKey) {
        String mapped = FLAT_NAMES.get(flatKey);
        if (mapped != null) {
            return mapped;
        }
        return flatKey.endsWith("-enabled") ? flatKey.substring(0, flatKey.length() - "-enabled".length()) : flatKey;
    }

    /**
     * Moves the flat {@code features} section of {@code config.yml} into a new
     * {@code features.yml} seeded from the bundled copy.
     *
     * @return whether anything was moved; false when the file already exists or
     *     {@code config.yml} has no {@code features} section
     */
    static boolean extract(File dataFolder, Function<String, InputStream> resources) throws IOException {
        File target = new File(dataFolder, FILE);
        File config = new File(dataFolder, "config.yml");
        if (target.exists() || !config.isFile()) {
            return false;
        }
        ConfigurationSection source = YamlConfiguration.loadConfiguration(config).getConfigurationSection(ROOT);
        if (source == null) {
            return false;
        }
        YamlConfiguration out = new YamlConfiguration();
        try (InputStream bundled = resources.apply(FILE)) {
            if (bundled != null) {
                out.load(new InputStreamReader(bundled, StandardCharsets.UTF_8));
            }
        } catch (InvalidConfigurationException exception) {
            throw new IOException("The bundled " + FILE + " is not valid YAML", exception);
        }
        for (String key : source.getKeys(false)) {
            if (source.isBoolean(key)) {
                out.set(ROOT + "." + featureOf(key) + ".enabled", source.getBoolean(key));
            }
        }
        out.save(target);

        String text = Files.readString(config.toPath(), StandardCharsets.UTF_8);
        String newline = text.contains("\r\n") ? "\r\n" : "\n";
        List<String> lines = new ArrayList<>(Arrays.asList(text.split("\r?\n", -1)));
        DatabaseConfig.cut(lines, ROOT);
        Files.writeString(config.toPath(), String.join(newline, lines), StandardCharsets.UTF_8);
        return true;
    }
}
