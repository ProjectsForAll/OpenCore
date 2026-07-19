package gg.drak.opendonut.items;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class RenameCommands {
   private RenameCommands() {
   }

   public static void register(JavaPlugin plugin) {
      PluginCommand command = plugin.getCommand("rename");
      if (command == null) {
         plugin.getLogger().warning("[Rename] /rename command is missing from plugin.yml");
         return;
      }

      RenameCommand handler = new RenameCommand();
      command.setExecutor(handler);
      command.setTabCompleter(handler);
   }
}
