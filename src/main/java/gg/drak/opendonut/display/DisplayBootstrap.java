package gg.drak.opendonut.display;

import gg.drak.opendonut.DonutSMPCore;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class DisplayBootstrap {
   private DisplayBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      NickRepository repository = new NickRepository();
      new NickManager(repository);
      new DisplayNameService(core);

      plugin.getServer().getPluginManager().registerEvents(new ConnectionMessageListener(core), plugin);

      NickManager.getInstance().applyAllOnline();
      OpenDonutPlaceholderExpansion.registerIfAvailable(core);

      NickCommand nickCommand = new NickCommand();
      bind(plugin, "nick", nickCommand, nickCommand);

      plugin.getLogger().info("[Display] Nicknames, display names, and connection messages initialized.");
   }

   private static void bind(JavaPlugin plugin, String name, Object executor, Object completer) {
      PluginCommand command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("Display command /" + name + " is missing from plugin.yml");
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
