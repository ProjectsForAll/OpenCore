package gg.drak.opendonut.store;

import gg.drak.opendonut.menu.YamlMenuBootstrap;
import gg.drak.opendonut.menu.YamlMenuConfig;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class StoreBootstrap {
   private static YamlMenuConfig config;

   private StoreBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      if (!plugin.getConfig().getBoolean("commands.store", true)) {
         plugin.getLogger().info("[Store] /store is disabled in config.");
         return;
      }

      config = YamlMenuConfig.loadStore(plugin);
      YamlMenuBootstrap.ensureListener(plugin);

      StoreCommand command = new StoreCommand();
      bind(plugin, "store", command, command);
      plugin.getLogger().info("[Store] /store GUI ready (" + config.getFile().getName() + ").");
   }

   public static YamlMenuConfig getConfig() {
      return config;
   }

   public static void reload() {
      if (config != null) {
         config.reload();
      }
   }

   private static void bind(JavaPlugin plugin, String name, Object executor, Object completer) {
      PluginCommand command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("[Store] Command /" + name + " is missing from plugin.yml");
         return;
      }
      if (executor instanceof org.bukkit.command.CommandExecutor commandExecutor) {
         command.setExecutor(commandExecutor);
      }
      if (completer instanceof org.bukkit.command.TabCompleter tabCompleter) {
         command.setTabCompleter(tabCompleter);
      }
   }
}
