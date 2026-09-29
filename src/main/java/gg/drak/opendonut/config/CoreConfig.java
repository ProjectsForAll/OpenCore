package gg.drak.opendonut.config;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** {@code config.yml}, with shortcuts for the feature toggles. */
public final class CoreConfig {
    private final YamlFile file;

    public CoreConfig(JavaPlugin plugin) {
        this.file = new YamlFile(plugin, "config.yml", true);
    }

    public void reload() {
        file.reload();
    }

    public void save() {
        file.save();
    }

    public YamlConfiguration yaml() {
        return file.yaml();
    }

    /**
     * {@code features.<name>-enabled}, or {@code commands.<rest>} for a name written as
     * {@code cmd:<rest>}. Anything missing counts as on.
     */
    public boolean feature(String name) {
        if (name.startsWith("cmd:")) {
            return file.yaml().getBoolean("commands." + name.substring(4), true);
        }
        return file.yaml().getBoolean("features." + name + "-enabled", true);
    }

    public void setFeature(String name, boolean enabled) {
        file.yaml().set("features." + name + "-enabled", enabled);
        file.save();
    }

    public ConfigurationSection section(String path) {
        ConfigurationSection section = file.yaml().getConfigurationSection(path);
        return section == null ? file.yaml().createSection(path) : section;
    }

    public String string(String path, String fallback) {
        return file.yaml().getString(path, fallback);
    }

    public int integer(String path, int fallback) {
        return file.yaml().getInt(path, fallback);
    }

    public long number(String path, long fallback) {
        return file.yaml().getLong(path, fallback);
    }

    public double decimal(String path, double fallback) {
        return file.yaml().getDouble(path, fallback);
    }

    public boolean bool(String path, boolean fallback) {
        return file.yaml().getBoolean(path, fallback);
    }
}
