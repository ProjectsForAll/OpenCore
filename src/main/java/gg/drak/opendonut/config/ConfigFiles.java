package gg.drak.opendonut.config;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Menu and feature YAML files other than {@code config.yml} and {@code messages.yml},
 * loaded on first use and re-read on reload. Missing keys fall back to the bundled copy
 * but are not written back, so an admin can delete a menu item and have it stay gone.
 */
public final class ConfigFiles {
    private final JavaPlugin plugin;
    private final Map<String, YamlFile> files = new ConcurrentHashMap<>();

    public ConfigFiles(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /** {@code path} relative to the data folder, such as {@code guis/settings.yml}. */
    public YamlConfiguration get(String path) {
        return file(path).yaml();
    }

    public YamlFile file(String path) {
        return files.computeIfAbsent(path, key -> new YamlFile(plugin, key, false));
    }

    public void reload() {
        files.values().forEach(YamlFile::reload);
    }
}
