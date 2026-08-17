package gg.drak.opendonut.config;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import skido.o0oOKKoOoOK;

/**
 * Prevents the obfuscated config updater from overwriting user-defined sections in config.yml.
 * Also repairs unparsable on-disk YAML (e.g. unescaped apostrophes in GUI lore) from jar defaults
 * so a single bad file cannot disable OpenDonut during enable.
 */
public final class ConfigProtection {
   private static final String CONFIG_FILE = "config.yml";
   private static final String[] PROTECTED_SECTIONS = {
      "donutcrates",
      "donutkeyall",
      "inventory-backup",
   };

   private ConfigProtection() {
   }

   public static void protectAndUpdateConfigs(JavaPlugin plugin, Runnable updateAction) {
      registerProtectedSections(plugin);
      Map<String, Object> savedSections = readProtectedSections(plugin);
      repairInvalidYamlFiles(plugin);

      try {
         updateAction.run();
      } catch (Throwable updateFailure) {
         // One corrupt GUI/config YAML (e.g. unescaped apostrophe) must not disable the whole plugin.
         plugin.getLogger().log(
            Level.SEVERE,
            "[Config] Config update failed — continuing with existing files. Fix invalid YAML under "
               + plugin.getDataFolder().getPath()
               + " then restart.",
            updateFailure
         );
      }

      try {
         restoreProtectedSections(plugin, savedSections);
         plugin.reloadConfig();
      } catch (Throwable restoreFailure) {
         plugin.getLogger().log(
            Level.SEVERE,
            "[Config] Failed to restore protected config.yml sections after update.",
            restoreFailure
         );
      }
   }

   /**
    * Replace unparsable data-folder YAML with the jar default when available.
    * Broken originals are kept beside the file as {@code *.invalid.yml}.
    */
   private static void repairInvalidYamlFiles(JavaPlugin plugin) {
      File dataFolder = plugin.getDataFolder();
      if (!dataFolder.isDirectory()) {
         return;
      }

      repairIfInvalid(plugin, new File(dataFolder, CONFIG_FILE), CONFIG_FILE);
      File guisFolder = new File(dataFolder, "guis");
      if (!guisFolder.isDirectory()) {
         return;
      }
      repairYamlFiles(plugin, guisFolder, "guis");
   }

   private static void repairYamlFiles(JavaPlugin plugin, File folder, String resourceFolder) {
      File[] files = folder.listFiles();
      if (files == null) {
         return;
      }
      for (File file : files) {
         if (file.isDirectory()) {
            repairYamlFiles(plugin, file, resourceFolder + "/" + file.getName());
         } else if (file.getName().endsWith(".yml") && !file.getName().endsWith(".invalid.yml")) {
            repairIfInvalid(plugin, file, resourceFolder + "/" + file.getName());
         }
      }
   }

   private static void repairIfInvalid(JavaPlugin plugin, File file, String resourcePath) {
      if (!file.isFile()) {
         return;
      }
      try {
         new YamlConfiguration().load(file);
         return;
      } catch (IOException | InvalidConfigurationException ignored) {
         // fall through to restore
      }

      try (InputStream stream = plugin.getResource(resourcePath)) {
         if (stream == null) {
            plugin.getLogger().severe(
               "[Config] Invalid YAML " + file.getPath() + " and no jar default for " + resourcePath
            );
            return;
         }
         File backup = new File(file.getParentFile(), file.getName() + ".invalid.yml");
         Files.move(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
         Files.copy(stream, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
         new YamlConfiguration().load(file);
         plugin.getLogger().warning(
            "[Config] Restored invalid " + resourcePath + " from jar defaults (backup: " + backup.getName() + ")"
         );
      } catch (IOException | InvalidConfigurationException restoreFailure) {
         plugin.getLogger().log(
            Level.SEVERE,
            "[Config] Failed to restore " + resourcePath + " from jar defaults.",
            restoreFailure
         );
      }
   }

   private static void registerProtectedSections(JavaPlugin plugin) {
      try {
         Field field = o0oOKKoOoOK.class.getDeclaredField("IGNORED_SECTIONS");
         field.setAccessible(true);
         @SuppressWarnings("unchecked")
         Map<String, List<String>> ignored = (Map<String, List<String>>) field.get(null);
         List<String> merged = new ArrayList<>(ignored.getOrDefault(CONFIG_FILE, List.of()));
         for (String section : PROTECTED_SECTIONS) {
            if (!merged.contains(section)) {
               merged.add(section);
            }
         }
         ignored.put(CONFIG_FILE, merged);
         plugin.getLogger().info("[Config] Ignored config.yml sections: " + String.join(", ", merged));
      } catch (ReflectiveOperationException exception) {
         plugin.getLogger().warning(
            "[Config] Failed to merge ignored sections via reflection, falling back: " + exception.getMessage()
         );
         o0oOKKoOoOK.addIgnoredSections(CONFIG_FILE, PROTECTED_SECTIONS);
      }
   }

   private static Map<String, Object> readProtectedSections(JavaPlugin plugin) {
      LinkedHashMap<String, Object> saved = new LinkedHashMap<>();
      File configFile = new File(plugin.getDataFolder(), CONFIG_FILE);
      if (!configFile.exists()) {
         return saved;
      }

      YamlConfiguration config = loadConfigurationSafely(plugin, configFile);
      for (String section : PROTECTED_SECTIONS) {
         ConfigurationSection configurationSection = config.getConfigurationSection(section);
         if (configurationSection != null) {
            saved.put(section, deepCopySection(configurationSection));
         }
      }
      return saved;
   }

   private static Map<String, Object> deepCopySection(ConfigurationSection section) {
      Map<String, Object> map = new LinkedHashMap<>();
      for (String key : section.getKeys(false)) {
         Object value = section.get(key);
         if (value instanceof ConfigurationSection nested) {
            map.put(key, deepCopySection(nested));
         } else if (value instanceof List<?> list) {
            map.put(key, new ArrayList<>(list));
         } else {
            map.put(key, value);
         }
      }
      return map;
   }

   private static void restoreProtectedSections(JavaPlugin plugin, Map<String, Object> savedSections) {
      if (savedSections.isEmpty()) {
         return;
      }

      File configFile = new File(plugin.getDataFolder(), CONFIG_FILE);
      YamlConfiguration config = loadConfigurationSafely(plugin, configFile);
      if (!configFile.exists() || config.getKeys(false).isEmpty()) {
         plugin.getLogger().warning("[Config] config.yml was missing or invalid after update — restoring jar defaults.");
         config = loadDefaultConfiguration(plugin);
      }

      for (Map.Entry<String, Object> entry : savedSections.entrySet()) {
         config.set(entry.getKey(), entry.getValue());
      }

      try {
         config.save(configFile);
         plugin.getLogger().info("[Config] Preserved user-defined sections: " + String.join(", ", savedSections.keySet()));
      } catch (IOException exception) {
         plugin.getLogger().severe("[Config] Failed to restore protected config sections: " + exception.getMessage());
      }
   }

   private static YamlConfiguration loadConfigurationSafely(JavaPlugin plugin, File configFile) {
      YamlConfiguration config = new YamlConfiguration();
      if (!configFile.exists()) {
         return config;
      }

      try {
         config.load(configFile);
         return config;
      } catch (IOException | InvalidConfigurationException exception) {
         plugin.getLogger().log(
            Level.WARNING,
            "[Config] Could not parse " + configFile.getPath() + ": " + exception.getMessage()
         );
         return new YamlConfiguration();
      }
   }

   private static YamlConfiguration loadDefaultConfiguration(JavaPlugin plugin) {
      YamlConfiguration config = new YamlConfiguration();
      try (InputStream stream = plugin.getResource(CONFIG_FILE)) {
         if (stream == null) {
            plugin.getLogger().warning("[Config] Default " + CONFIG_FILE + " missing from plugin jar.");
            return config;
         }
         config.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
      } catch (IOException | InvalidConfigurationException exception) {
         plugin.getLogger().log(Level.SEVERE, "[Config] Failed to load default " + CONFIG_FILE, exception);
      }
      return config;
   }
}
