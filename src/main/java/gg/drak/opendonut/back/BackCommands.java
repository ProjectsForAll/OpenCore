package gg.drak.opendonut.back;

import org.bukkit.plugin.java.JavaPlugin;

public final class BackCommands {
   private BackCommands() {
   }

   public static void register(JavaPlugin plugin) {
      plugin.getServer().getPluginManager().registerEvents(new BackListener(), plugin);

      BackCommand backCommand = new BackCommand();
      bind(plugin, "back", backCommand);
      bind(plugin, "dback", backCommand);
   }

   private static void bind(JavaPlugin plugin, String name, BackCommand handler) {
      var command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("Back command /" + name + " is missing from plugin.yml");
         return;
      }
      command.setExecutor(handler);
      command.setTabCompleter(handler);
   }
}
