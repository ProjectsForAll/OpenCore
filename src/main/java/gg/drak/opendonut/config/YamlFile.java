package gg.drak.opendonut.config;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * A YAML file in the plugin data folder, seeded from the copy bundled in the jar.
 *
 * <p>The bundled copy is always attached as the defaults, so a key missing from the
 * server's file still reads the shipped value. With {@code mergeDefaults}, missing keys
 * are also written back into the file so admins can see and edit them; that is right
 * for settings files but wrong for menu layouts, where a removed item must stay removed.
 */
public final class YamlFile {
    private final JavaPlugin plugin;
    private final String resource;
    private final File file;
    private final boolean mergeDefaults;
    private YamlConfiguration yaml = new YamlConfiguration();

    public YamlFile(JavaPlugin plugin, String resource, boolean mergeDefaults) {
        this.plugin = plugin;
        this.resource = resource;
        this.file = new File(plugin.getDataFolder(), resource);
        this.mergeDefaults = mergeDefaults;
        reload();
    }

    public void reload() {
        boolean bundled = plugin.getResource(resource) != null;
        if (!file.exists()) {
            if (bundled) {
                plugin.saveResource(resource, false);
            } else {
                File parent = file.getParentFile();
                if (parent != null) {
                    parent.mkdirs();
                }
            }
        }
        YamlConfiguration loaded = YamlConfiguration.loadConfiguration(file);
        if (bundled) {
            try (InputStream in = plugin.getResource(resource)) {
                YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                        new InputStreamReader(in, StandardCharsets.UTF_8));
                loaded.setDefaults(defaults);
                if (mergeDefaults && !loaded.getKeys(true).containsAll(defaults.getKeys(true))) {
                    loaded.options().copyDefaults(true);
                    loaded.save(file);
                    loaded.options().copyDefaults(false);
                }
            } catch (IOException exception) {
                plugin.getLogger().log(Level.WARNING, "Could not read bundled defaults for " + resource, exception);
            }
        }
        this.yaml = loaded;
    }

    public void save() {
        try {
            yaml.save(file);
        } catch (IOException exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not save " + resource, exception);
        }
    }

    public YamlConfiguration yaml() {
        return yaml;
    }

    public File file() {
        return file;
    }
}
