package gg.drak.opendonut.progression;

import gg.drak.opendonut.DonutSMPCore;
import java.io.File;
import java.util.EnumMap;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Loads {@code progression.yml} (XP weights per {@link ProgressionStatType}).
 */
public final class ProgressionConfig {
   private static final String FILE_NAME = "progression.yml";
   private static volatile ProgressionConfig instance = new ProgressionConfig(defaultWeights());

   private final Map<ProgressionStatType, Double> weights;

   private ProgressionConfig(Map<ProgressionStatType, Double> weights) {
      this.weights = weights;
   }

   public static ProgressionConfig get() {
      return instance;
   }

   public static void reload() {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null) {
         instance = new ProgressionConfig(defaultWeights());
         return;
      }
      instance = load(core);
   }

   public static ProgressionConfig load(JavaPlugin plugin) {
      File file = new File(plugin.getDataFolder(), FILE_NAME);
      if (!file.exists()) {
         plugin.saveResource(FILE_NAME, false);
      }

      FileConfiguration config = YamlConfiguration.loadConfiguration(file);
      EnumMap<ProgressionStatType, Double> weights = defaultWeights();
      ConfigurationSection section = config.getConfigurationSection("weights");
      if (section != null) {
         for (ProgressionStatType type : ProgressionStatType.values()) {
            String key = type.getConfigKey();
            if (section.contains(key)) {
               weights.put(type, Math.max(0.0D, section.getDouble(key, type.getDefaultWeight())));
            }
         }
      }

      return new ProgressionConfig(Map.copyOf(weights));
   }

   public double getWeight(ProgressionStatType type) {
      if (type == null) {
         return 0.0D;
      }
      return this.weights.getOrDefault(type, type.getDefaultWeight());
   }

   private static EnumMap<ProgressionStatType, Double> defaultWeights() {
      EnumMap<ProgressionStatType, Double> weights = new EnumMap<>(ProgressionStatType.class);
      for (ProgressionStatType type : ProgressionStatType.values()) {
         weights.put(type, type.getDefaultWeight());
      }
      return weights;
   }
}
