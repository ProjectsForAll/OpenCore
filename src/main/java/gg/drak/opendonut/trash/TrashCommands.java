package gg.drak.opendonut.trash;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class TrashCommands {
   private TrashCommands() {
   }

   public static void register(JavaPlugin plugin) {
      plugin.getServer().getPluginManager().registerEvents(new TrashGuiListener(), plugin);

      TrashCommand handler = new TrashCommand();
      bind(plugin, "trashcan", handler, handler);
   }

   private static void bind(JavaPlugin plugin, String name, Object handler, Object tabCompleter) {
      PluginCommand command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("Trash command /" + name + " is missing from plugin.yml");
         return;
      }

      if (handler instanceof org.bukkit.command.CommandExecutor executor) {
         command.setExecutor(executor);
      }
      if (tabCompleter instanceof org.bukkit.command.TabCompleter completer) {
         command.setTabCompleter(completer);
      }
   }
}
