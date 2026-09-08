package gg.drak.opendonut.enderchest;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class EnderChestCommands {
   private EnderChestCommands() {
   }

   public static void register(JavaPlugin plugin) {
      OfflineEnderChestGui.GuiListener.register(plugin);

      EnderChestCommand handler = new EnderChestCommand();
      PluginCommand command = plugin.getCommand("enderchest");
      if (command == null) {
         plugin.getLogger().warning("[EnderChest] /enderchest command is missing from plugin.yml");
         return;
      }

      command.setExecutor(handler);
      command.setTabCompleter(handler);
   }
}
