package gg.drak.opendonut.serversettings;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class ServerSettingsBootstrap {
   private ServerSettingsBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      new ServerSettingsService(plugin);
      plugin.getServer().getPluginManager().registerEvents(new ServerSettingsGuiListener(), plugin);

      ServerSettingsCommand command = new ServerSettingsCommand();
      PluginCommand pluginCommand = plugin.getCommand("serversettings");
      if (pluginCommand == null) {
         plugin.getLogger().warning("[ServerSettings] Command /serversettings is missing from plugin.yml");
         return;
      }
      pluginCommand.setExecutor(command);
      plugin.getLogger().info("[ServerSettings] Live config toggle GUI ready.");
   }
}
