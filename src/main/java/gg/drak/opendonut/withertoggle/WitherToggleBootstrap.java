package gg.drak.opendonut.withertoggle;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class WitherToggleBootstrap {
   private static boolean listenersRegistered;

   private WitherToggleBootstrap() {
   }

   public static void resetForPluginReload() {
      listenersRegistered = false;
   }

   public static void register(JavaPlugin plugin) {
      WitherToggleService service = WitherToggleService.getInstance();
      if (!listenersRegistered || service == null) {
         service = new WitherToggleService(plugin);
         plugin.getServer().getPluginManager().registerEvents(new WitherToggleListener(service), plugin);
         listenersRegistered = true;
      }

      WitherToggleCommand command = new WitherToggleCommand();
      PluginCommand pluginCommand = plugin.getCommand("withertoggle");
      if (pluginCommand == null) {
         plugin.getLogger().warning("[WitherToggle] Command /withertoggle is missing from plugin.yml");
         return;
      }
      pluginCommand.setExecutor(command);
      pluginCommand.setTabCompleter(command);

      plugin.getLogger().info("[WitherToggle] Ready (status: " + service.describeStatus() + ").");
   }
}
