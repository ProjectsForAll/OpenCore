package gg.drak.opendonut.config;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Menu and feature YAML files other than {@code config.yml} and {@code messages.yml},
 * loaded on first use and re-read on reload. Missing keys fall back to the bundled copy
 * but are not written back, so an admin can delete a menu item and have it stay gone.
 */
public final class ConfigFiles {
    private final Map<String, YamlFile> files = new ConcurrentHashMap<>();

    /** {@code path} relative to the data folder, such as {@code guis/settings.yml}. */
    public YamlConfiguration get(String path) {
        return file(path).getYaml();
    }

    public YamlFile file(String path) {
        return files.computeIfAbsent(path, key -> new YamlFile(key, false));
    }

    public void reload() {
        files.values().forEach(YamlFile::reload);
    }

    /** Re-reads every loaded file under {@code folder} (such as {@code guis/}) and returns how many there were. */
    public int reload(String folder) {
        int count = 0;
        for (Map.Entry<String, YamlFile> entry : files.entrySet()) {
            if (entry.getKey().startsWith(folder)) {
                entry.getValue().reload();
                count++;
            }
        }
        return count;
    }
}
