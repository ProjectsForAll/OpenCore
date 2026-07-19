package gg.drak.opendonut.items;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class EnchantCommands {
   private EnchantCommands() {
   }

   public static void register(JavaPlugin plugin) {
      PluginCommand command = plugin.getCommand("enchant");
      if (command == null) {
         plugin.getLogger().warning("[Enchant] /enchant command is missing from plugin.yml");
         return;
      }

      EnchantCommand handler = new EnchantCommand();
      command.setExecutor(handler);
      command.setTabCompleter(handler);
   }
}
