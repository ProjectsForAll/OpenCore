package gg.drak.opendonut.commands;

import gg.drak.opendonut.util.LegacyColors;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandMap;
import org.bukkit.command.Command;
import org.bukkit.command.PluginIdentifiableCommand;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.SimpleCommandMap;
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

   /**
    * Re-registers the commands declared in plugin.yml. PlugMan can disable and
    * enable the same plugin instance, in which case Bukkit does not always put
    * the commands back into the live command map for us.
    */
   public static void ensureAllPluginCommands(JavaPlugin plugin) {
      for (String name : plugin.getDescription().getCommands().keySet()) {
         PluginCommand command = plugin.getCommand(name);
         if (command == null) {
            continue;
         }
         ensureInCommandMap(plugin, command);
      }
   }

   /**
    * Removes commands owned by this plugin before a PlugMan reload. This also
    * removes dynamically registered commands implementing PluginIdentifiableCommand,
    * preventing stale executors from an older plugin lifecycle from winning the
    * unqualified command label after re-enable.
    */
   public static void unregisterPluginCommands(JavaPlugin plugin) {
      try {
         Field commandMapField = Bukkit.getServer().getClass().getDeclaredField("commandMap");
         commandMapField.setAccessible(true);
         CommandMap commandMap = (CommandMap) commandMapField.get(Bukkit.getServer());
         Field knownCommandsField = SimpleCommandMap.class.getDeclaredField("knownCommands");
         knownCommandsField.setAccessible(true);
         @SuppressWarnings("unchecked")
         Map<String, Command> knownCommands = (Map<String, Command>) knownCommandsField.get(commandMap);

         Set<Command> removed = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
         Set<String> labels = new HashSet<>();
         List<String> keysToRemove = new ArrayList<>();
         for (Map.Entry<String, Command> entry : new ArrayList<>(knownCommands.entrySet())) {
            Command command = entry.getValue();
            if (!(command instanceof PluginIdentifiableCommand identifiable) || identifiable.getPlugin() != plugin) {
               continue;
            }
            removed.add(command);
            String key = entry.getKey().toLowerCase(Locale.ROOT);
            labels.add(key.substring(key.indexOf(':') + 1));
            labels.add(command.getName().toLowerCase(Locale.ROOT));
            command.getAliases().forEach(alias -> labels.add(alias.toLowerCase(Locale.ROOT)));
            keysToRemove.add(entry.getKey());
         }
         for (String key : keysToRemove) {
            knownCommands.remove(key);
         }

         // Restore an unqualified label to another plugin's namespaced command
         // when the removed plugin had shadowed it.
         for (String label : labels) {
            if (knownCommands.containsKey(label)) {
               continue;
            }
            for (Map.Entry<String, Command> entry : new ArrayList<>(knownCommands.entrySet())) {
               String key = entry.getKey().toLowerCase(Locale.ROOT);
               if (key.indexOf(':') > 0 && key.substring(key.indexOf(':') + 1).equals(label)
                  && !removed.contains(entry.getValue())) {
                  knownCommands.put(label, entry.getValue());
                  break;
               }
            }
         }
      } catch (ReflectiveOperationException | RuntimeException exception) {
         plugin.getLogger().warning("[Commands] Failed to clean command map for reload: " + exception.getMessage());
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
