package gg.drak.opencore.config;

import gg.drak.opencore.OpenCore;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.logging.Logger;
import lombok.experimental.UtilityClass;

/**
 * Moves the data folder of the plugin's former name, {@code plugins/OpenDonut/}, to
 * {@code plugins/OpenCore/}, so a renamed install keeps its config, SQLite database and
 * 2.x import files.
 *
 * <p>Runs at load, before anything reads the data folder. The move happens only while the
 * new folder is missing or empty; when both hold files, the old one is left untouched and
 * the owner is told to merge them by hand. It logs through the plain Bukkit logger, since
 * BukkitOfUtils' logging is not ready while plugins load.
 */
@UtilityClass
public class DataFolderMove {
    public static final String LEGACY_NAME = "OpenDonut";

    public static void moveLegacyFolder() {
        OpenCore plugin = OpenCore.getInstance();
        Logger log = plugin.getLogger();
        File target = plugin.getDataFolder();
        File legacy = new File(target.getParentFile(), LEGACY_NAME);
        if (!legacy.isDirectory() || legacy.getAbsoluteFile().equals(target.getAbsoluteFile())) {
            return;
        }
        if (target.exists() && !isEmptyDirectory(target)) {
            log.warning("Both plugins/" + LEGACY_NAME + "/ and plugins/" + target.getName() + "/ exist. "
                    + "OpenCore uses plugins/" + target.getName() + "/; move anything you still need over from "
                    + "plugins/" + LEGACY_NAME + "/ by hand.");
            return;
        }
        try {
            if (target.exists()) {
                Files.delete(target.toPath());
            }
            Files.move(legacy.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE);
            log.warning("Moved plugins/" + LEGACY_NAME + "/ to plugins/" + target.getName() + "/ "
                    + "(OpenDonut is now OpenCore).");
        } catch (IOException exception) {
            log.severe("Could not move plugins/" + LEGACY_NAME + "/ to plugins/" + target.getName() + "/: "
                    + exception.getMessage() + ". Stop the server and move the folder by hand, "
                    + "or OpenCore starts with fresh files.");
        }
    }

    private static boolean isEmptyDirectory(File folder) {
        String[] entries = folder.list();
        return folder.isDirectory() && entries != null && entries.length == 0;
    }
}
