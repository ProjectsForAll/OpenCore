package gg.drak.opendonut.commands;

import gg.drak.opendonut.util.LegacyColors;
import java.lang.reflect.Field;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandMap;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.plugin.java.JavaPlugin;
import skido.oOo0o0o0KoOK;

/**
 * Shared helpers for binding {@code plugin.yml} commands and keeping them in the server command map.
 */
public final class CommandSupport {
   public static final String DISABLED_MESSAGE_KEY = "general.command-disabled";
   public static final String DISABLED_MESSAGE_DEFAULT = "&cThis command is currently disabled.";

   private static final DisabledFeatureCommand DISABLED = new DisabledFeatureCommand();

   private CommandSupport() {
   }

   public static String disabledMessage() {
      return LegacyColors.color(oOo0o0o0KoOK.get(DISABLED_MESSAGE_KEY, DISABLED_MESSAGE_DEFAULT));
   }

   public static void bind(JavaPlugin plugin, String name, CommandExecutor executor) {
      bind(plugin, name, executor, executor instanceof TabCompleter tabCompleter ? tabCompleter : null);
   }

   public static void bind(JavaPlugin plugin, String name, CommandExecutor executor, TabCompleter tabCompleter) {
      PluginCommand command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("[Commands] /" + name + " is missing from plugin.yml");
         return;
      }
      command.setExecutor(executor);
      if (tabCompleter != null) {
         command.setTabCompleter(tabCompleter);
      } else {
         command.setTabCompleter(null);
      }
      ensureInCommandMap(plugin, command);
   }

   /**
    * Keeps the command registered but replies with {@link #disabledMessage()} when used.
    * Prefer this over removing commands from the map (which makes Bukkit echo {@code /command}).
    */
   public static void bindDisabled(JavaPlugin plugin, String... names) {
      for (String name : names) {
         if (name == null || name.isBlank()) {
            continue;
         }
         PluginCommand command = plugin.getCommand(name);
         if (command == null) {
            // Aliases are not returned by getCommand — skip quietly.
            continue;
         }
         command.setExecutor(DISABLED);
         command.setTabCompleter(DISABLED);
         ensureInCommandMap(plugin, command);
      }
   }

   public static void ensureInCommandMap(JavaPlugin plugin, PluginCommand command) {
      try {
         Field commandMapField = Bukkit.getServer().getClass().getDeclaredField("commandMap");
         commandMapField.setAccessible(true);
         CommandMap commandMap = (CommandMap) commandMapField.get(Bukkit.getServer());
         commandMap.register(plugin.getDescription().getName().toLowerCase(), command);
      } catch (ReflectiveOperationException exception) {
         plugin.getLogger().warning(
            "[Commands] Failed to ensure /" + command.getName() + " in command map: " + exception.getMessage()
         );
      }
   }

   public static void bindOrDisabled(
      JavaPlugin plugin,
      boolean enabled,
      CommandExecutor executor,
      TabCompleter tabCompleter,
      String... names
   ) {
      if (enabled) {
         for (String name : names) {
            bind(plugin, name, executor, tabCompleter);
         }
      } else {
         bindDisabled(plugin, names);
      }
   }

   public static List<String> noCompletions() {
      return List.of();
   }
}
