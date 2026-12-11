package gg.drak.opencore.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/** {@code config.yml}, with the feature switches of {@code features.yml} alongside. */
public final class CoreConfig {
    private final FeaturesConfig features;
    private final YamlFile file;

    public CoreConfig() {
        // Ahead of config.yml: it moves the feature switches out of that file, which this
        // class would otherwise hold in memory and write back on its next save.
        this.features = new FeaturesConfig();
        this.file = new YamlFile("config.yml", true);
    }

    public void reload() {
        features.reload();
        file.reload();
    }

    public FeaturesConfig features() {
        return features;
    }

    public void save() {
        file.save();
    }

    public YamlConfiguration yaml() {
        return file.getYaml();
    }

    /**
     * Whether the feature {@code name} (a dotted path in {@code features.yml}, such as
     * {@code rtp.overworld}) and every feature above it are on, or {@code commands.<rest>}
     * in {@code config.yml} for a name written as {@code cmd:<rest>}. Anything missing
     * counts as on.
     */
    public boolean feature(String name) {
        if (name.startsWith("cmd:")) {
            return file.getYaml().getBoolean("commands." + name.substring(4), true);
        }
        return features.enabled(name);
    }

    public void setFeature(String name, boolean enabled) {
        features.set(name, enabled);
    }

    public ConfigurationSection section(String path) {
        ConfigurationSection section = file.getYaml().getConfigurationSection(path);
        return section == null ? file.getYaml().createSection(path) : section;
    }

    public String string(String path, String fallback) {
        return file.getYaml().getString(path, fallback);
    }

    public int integer(String path, int fallback) {
        return file.getYaml().getInt(path, fallback);
    }

    public long number(String path, long fallback) {
        return file.getYaml().getLong(path, fallback);
    }

    public double decimal(String path, double fallback) {
        return file.getYaml().getDouble(path, fallback);
    }

    public boolean bool(String path, boolean fallback) {
        return file.getYaml().getBoolean(path, fallback);
    }
}
