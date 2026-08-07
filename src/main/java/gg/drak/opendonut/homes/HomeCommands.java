package gg.drak.opendonut.homes;

import org.bukkit.plugin.java.JavaPlugin;

public final class HomeCommands {
   private HomeCommands() {
   }

   public static void register(JavaPlugin plugin) {
      HomeCommand homeCommand = new HomeCommand();
      SetHomeCommand setHomeCommand = new SetHomeCommand();
      DelHomeCommand delHomeCommand = new DelHomeCommand();

      bind(plugin, "home", homeCommand, homeCommand);
      bind(plugin, "homes", homeCommand, homeCommand);
      bind(plugin, "sethome", setHomeCommand, setHomeCommand);
      bind(plugin, "delhome", delHomeCommand, delHomeCommand);

      plugin.getServer().getPluginManager().registerEvents(new HomesGuiListener(), plugin);
   }

   private static void bind(
      JavaPlugin plugin,
      String name,
      org.bukkit.command.CommandExecutor executor,
      org.bukkit.command.TabCompleter tabCompleter
   ) {
      var command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("Homes command /" + name + " is missing from plugin.yml");
         return;
      }
      command.setExecutor(executor);
      command.setTabCompleter(tabCompleter);
   }
}
