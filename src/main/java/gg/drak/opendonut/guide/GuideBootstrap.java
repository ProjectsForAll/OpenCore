package gg.drak.opendonut.guide;

import gg.drak.opendonut.menu.YamlMenuBootstrap;
import gg.drak.opendonut.menu.YamlMenuConfig;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class GuideBootstrap {
   private static YamlMenuConfig config;

   private GuideBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      if (!plugin.getConfig().getBoolean("commands.guide", true)) {
         plugin.getLogger().info("[Guide] /guide is disabled in config.");
         return;
      }

      config = YamlMenuConfig.loadGuide(plugin);
      YamlMenuBootstrap.ensureListener(plugin);

      GuideCommand command = new GuideCommand();
      bind(plugin, "guide", command, command);
      plugin.getLogger().info("[Guide] /guide GUI ready (" + config.getFile().getName() + ").");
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
         plugin.getLogger().warning("[Guide] Command /" + name + " is missing from plugin.yml");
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
