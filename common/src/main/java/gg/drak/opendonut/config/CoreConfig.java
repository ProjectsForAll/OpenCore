package gg.drak.opendonut.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/** {@code config.yml}, with shortcuts for the feature toggles. */
public final class CoreConfig {
    private final YamlFile file;

    public CoreConfig() {
        this.file = new YamlFile("config.yml", true);
    }

    public void reload() {
        file.reload();
    }

    public void save() {
        file.save();
    }

    public YamlConfiguration yaml() {
        return file.getYaml();
    }

    /**
     * {@code features.<name>-enabled}, or {@code commands.<rest>} for a name written as
     * {@code cmd:<rest>}. Anything missing counts as on.
     */
    public boolean feature(String name) {
        if (name.startsWith("cmd:")) {
            return file.getYaml().getBoolean("commands." + name.substring(4), true);
        }
        return file.getYaml().getBoolean("features." + name + "-enabled", true);
    }

    public void setFeature(String name, boolean enabled) {
        file.getYaml().set("features." + name + "-enabled", enabled);
        file.save();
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
