package gg.drak.opendonut.config;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import skido.o0oOKKoOoOK;

/**
 * Prevents the obfuscated config updater from overwriting user-defined sections in config.yml.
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

      updateAction.run();

      restoreProtectedSections(plugin, savedSections);
      plugin.reloadConfig();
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

      YamlConfiguration config = YamlConfiguration.loadConfiguration(configFile);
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
      YamlConfiguration config = YamlConfiguration.loadConfiguration(configFile);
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
}
