package gg.drak.opendonut.cmi;

import gg.drak.opendonut.DonutSMPCore;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class CmiHomesBootstrap {
   private CmiHomesBootstrap() {
   }

   public static CmiHomesService register(JavaPlugin plugin) {
      CmiHomesRepository repository = new CmiHomesRepository((DonutSMPCore) plugin);
      CmiHomesService service = new CmiHomesService(repository);
      CmiHomesCommand command = new CmiHomesCommand(service);

      PluginCommand cmiHomes = plugin.getCommand("cmihomes");
      if (cmiHomes != null) {
         cmiHomes.setExecutor(command);
         cmiHomes.setTabCompleter(command);
      } else {
         plugin.getLogger().warning("[CmiHomes] /cmihomes command is missing from plugin.yml");
      }

      plugin.getServer().getPluginManager().registerEvents(new CmiHomesGuiListener(), plugin);

      if (CmiApiHomesProvider.isAvailable()) {
         plugin.getLogger().info("[CmiHomes] Using live CMI plugin API for home lookups.");
      } else if (repository.isAvailable()) {
         plugin.getLogger().info("[CmiHomes] Using CMI database at " + repository.getDatabaseFile().getPath());
      } else {
         plugin.getLogger().warning(
            "[CmiHomes] CMI plugin and database were not found — /cmihomes will be unavailable."
         );
      }

      return service;
   }
}
