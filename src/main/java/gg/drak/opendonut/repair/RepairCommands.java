package gg.drak.opendonut.repair;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class RepairCommands {
   private RepairCommands() {
   }

   public static void register(JavaPlugin plugin) {
      RepairCommand handler = new RepairCommand();
      PluginCommand command = plugin.getCommand("repair");
      if (command == null) {
         plugin.getLogger().warning("[Repair] /repair command is missing from plugin.yml");
         return;
      }

      command.setExecutor(handler);
      command.setTabCompleter(handler);
   }
}
