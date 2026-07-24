package gg.drak.opendonut.explosiontoggle;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class ExplosionToggleBootstrap {
   private static boolean listenersRegistered;

   private ExplosionToggleBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      ExplosionToggleService service = ExplosionToggleService.getInstance();
      if (service == null) {
         service = new ExplosionToggleService(plugin);
      }

      if (!listenersRegistered) {
         plugin.getServer().getPluginManager().registerEvents(new ExplosionToggleListener(service), plugin);
         listenersRegistered = true;
      }

      ExplosionToggleCommand command = new ExplosionToggleCommand();
      PluginCommand pluginCommand = plugin.getCommand("explosiontoggle");
      if (pluginCommand == null) {
         plugin.getLogger().warning("[ExplosionToggle] Command /explosiontoggle is missing from plugin.yml");
         return;
      }
      pluginCommand.setExecutor(command);
      pluginCommand.setTabCompleter(command);

      plugin.getLogger().info("[ExplosionToggle] Ready (status: " + service.describeStatus() + ").");
   }
}
