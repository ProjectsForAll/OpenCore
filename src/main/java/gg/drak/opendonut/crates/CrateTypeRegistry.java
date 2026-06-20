package gg.drak.opendonut.crates;

import gg.drak.opendonut.DonutSMPCore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import skido.oOo0Ko0o0K;
import skido.oOo0o0o0o0K;

/**
 * Reads crate type ids from {@code donutcrates} in config.yml instead of hardcoding enum names.
 * Custom section keys (for example {@code vote}) are mapped onto the fixed runtime enum slots.
 */
public final class CrateTypeRegistry {
   private static final Set<String> RESERVED_KEYS = Set.of("messages");
   private static final String RUNTIME_TYPE_KEY = "runtime-type";

   private CrateTypeRegistry() {
   }

   public static List<String> getConfiguredTypes() {
      return getConfiguredTypesInOrder();
   }

   public static List<String> getConfiguredTypesInOrder() {
      ConfigurationSection section = DonutSMPCore.getInstance().getConfig().getConfigurationSection("donutcrates");
      if (section == null) {
         return Collections.emptyList();
      }

      ArrayList<String> types = new ArrayList<>();
      for (String key : section.getKeys(false)) {
         if (!RESERVED_KEYS.contains(key.toLowerCase(Locale.ROOT))) {
            types.add(key.toLowerCase(Locale.ROOT));
         }
      }
      return types;
   }

   public static oOo0o0o0o0K resolveRuntimeType(String typeId) {
      if (typeId == null || typeId.isBlank()) {
         return null;
      }

      String normalized = typeId.toLowerCase(Locale.ROOT);
      oOo0o0o0o0K direct = oOo0o0o0o0K.fromName(normalized);
      if (direct != null && normalized.equals(direct.getConfigKey()) && isConfigured(normalized)) {
         return direct;
      }

      String configuredId = findConfiguredTypeId(normalized);
      if (configuredId == null) {
         return oOo0o0o0o0K.fromCommandName(normalized);
      }

      return mapConfiguredIdToRuntime(configuredId);
   }

   public static boolean isConfigured(String typeId) {
      if (typeId == null || typeId.isBlank()) {
         return false;
      }
      ConfigurationSection section = DonutSMPCore.getInstance().getConfig().getConfigurationSection("donutcrates." + typeId.toLowerCase(Locale.ROOT));
      return section != null;
   }

   public static boolean isRuntimeSupported(String typeId) {
      return resolveRuntimeType(typeId) != null;
   }

   public static String formatTypeList() {
      return String.join(", ", getConfiguredTypes());
   }

   /**
    * Mirrors custom {@code donutcrates} section keys onto the enum keys the shaded runtime reads.
    * This only changes the in-memory config; disk files keep the user's custom ids.
    */
   public static void applyRuntimeConfigBridge() {
      ConfigurationSection root = DonutSMPCore.getInstance().getConfig().getConfigurationSection("donutcrates");
      if (root == null) {
         return;
      }

      boolean changed = false;
      for (String configId : getConfiguredTypesInOrder()) {
         oOo0o0o0o0K runtimeType = mapConfiguredIdToRuntime(configId);
         if (runtimeType == null) {
            continue;
         }

         String enumKey = runtimeType.getConfigKey();
         if (configId.equalsIgnoreCase(enumKey)) {
            continue;
         }

         ConfigurationSection source = root.getConfigurationSection(configId);
         if (source == null) {
            continue;
         }

         copySection(root, enumKey, source);
         changed = true;
      }

      if (changed) {
         oOo0Ko0o0K.getInstance().reload();
      }
   }

   private static String findConfiguredTypeId(String input) {
      if (isConfigured(input)) {
         return input.toLowerCase(Locale.ROOT);
      }

      ConfigurationSection root = DonutSMPCore.getInstance().getConfig().getConfigurationSection("donutcrates");
      if (root == null) {
         return null;
      }

      for (String configId : getConfiguredTypesInOrder()) {
         ConfigurationSection section = root.getConfigurationSection(configId);
         if (section == null) {
            continue;
         }

         String commandName = section.getString("command-name", configId);
         if (commandName != null && commandName.equalsIgnoreCase(input)) {
            return configId;
         }
      }

      return null;
   }

   private static oOo0o0o0o0K mapConfiguredIdToRuntime(String configId) {
      ConfigurationSection section = DonutSMPCore.getInstance().getConfig().getConfigurationSection("donutcrates." + configId);
      if (section == null) {
         return null;
      }

      String runtimeType = section.getString(RUNTIME_TYPE_KEY);
      if (runtimeType != null && !runtimeType.isBlank()) {
         return oOo0o0o0o0K.fromName(runtimeType.toLowerCase(Locale.ROOT));
      }

      oOo0o0o0o0K direct = oOo0o0o0o0K.fromName(configId);
      if (direct != null) {
         return direct;
      }

      List<String> orderedTypes = getConfiguredTypesInOrder();
      int index = orderedTypes.indexOf(configId.toLowerCase(Locale.ROOT));
      if (index < 0) {
         return null;
      }

      oOo0o0o0o0K[] runtimeTypes = oOo0o0o0o0K.values();
      if (index >= runtimeTypes.length) {
         return null;
      }
      return runtimeTypes[index];
   }

   private static void copySection(ConfigurationSection root, String targetKey, ConfigurationSection source) {
      ConfigurationSection target = root.getConfigurationSection(targetKey);
      if (target == null) {
         target = root.createSection(targetKey);
      }

      for (String key : source.getKeys(true)) {
         target.set(key, source.get(key));
      }
   }
}
