package gg.drak.opendonut.config;

import gg.drak.opendonut.OpenDonut;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import lombok.experimental.UtilityClass;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Moves an OpenDonut 2.x configuration out of the way before the plugin reads it.
 *
 * <p>Version 3 shares the data folder with 2.x but uses different files, keys and
 * placeholders, and an existing file is never overwritten by the bundled one. So when the
 * folder holds a {@code config.yml} without {@code config-version}, every top-level YAML
 * file and the {@code guis/} and {@code rewards/} folders are moved into
 * {@code legacy-v2/}; the plugin then starts from fresh bundled files. Nothing is deleted.
 */
@UtilityClass
public class LegacyConfigs {
    public static final int VERSION = 3;

    public static void moveAsideIfLegacy() {
        OpenDonut plugin = OpenDonut.getInstance();
        File dataFolder = plugin.getDataFolder();
        File config = new File(dataFolder, "config.yml");
        if (!config.isFile() || YamlConfiguration.loadConfiguration(config).contains("config-version")) {
            return;
        }
        File target = new File(dataFolder, "legacy-v2");
        int suffix = 1;
        while (target.exists()) {
            target = new File(dataFolder, "legacy-v2-" + suffix++);
        }
        if (!target.mkdirs()) {
            plugin.logSevere("Found an OpenDonut 2.x config but could not create " + target + "; the old files will be read as-is.");
            return;
        }
        File[] entries = dataFolder.listFiles();
        if (entries == null) {
            return;
        }
        int moved = 0;
        for (File entry : entries) {
            boolean yaml = entry.isFile() && entry.getName().endsWith(".yml");
            boolean folder = entry.isDirectory() && (entry.getName().equals("guis") || entry.getName().equals("rewards"));
            if (!yaml && !folder) {
                continue;
            }
            try {
                Files.move(entry.toPath(), target.toPath().resolve(entry.getName()), StandardCopyOption.ATOMIC_MOVE);
                moved++;
            } catch (IOException exception) {
                plugin.logSevere("Could not move " + entry + " into " + target + ": " + exception.getMessage());
            }
        }
        Path relative = dataFolder.toPath().relativize(target.toPath());
        plugin.logWarning("============================================================");
        plugin.logWarning("OpenDonut 3 found an OpenDonut 2.x configuration.");
        plugin.logWarning("Moved " + moved + " old config file(s)/folder(s) into plugins/OpenDonut/" + relative + ".");
        plugin.logWarning("Fresh v3 files are being created; copy any settings you want over by hand.");
        plugin.logWarning("============================================================");
    }
}
