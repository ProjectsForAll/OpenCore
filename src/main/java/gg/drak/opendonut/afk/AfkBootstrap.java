package gg.drak.opendonut.afk;

import gg.drak.opendonut.DonutSMPCore;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import skido.oOKKo0oOK;

public final class AfkBootstrap {
   private static boolean listenersRegistered;

   private AfkBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.isFeatureEnabled("features.afk-enabled")) {
         plugin.getLogger().info("[AFK] Disabled via features.afk-enabled.");
         // Restore AFK zones GUI on /afk when status AFK is off but zones remain on.
         if (core != null && core.isFeatureEnabled("features.afk-zones-enabled") && plugin.getCommand("afk") != null) {
            plugin.getCommand("afk").setExecutor(new oOKKo0oOK());
         }
         return;
      }

      AfkService service = AfkService.getInstance();
      if (!listenersRegistered || service == null) {
         AfkRepository repository = new AfkRepository();
         service = new AfkService(core, repository);

         plugin.getServer().getPluginManager().registerEvents(new AfkListener(service), plugin);
         plugin.getServer().getPluginManager().registerEvents(new AfkStatsGuiListener(), plugin);
         listenersRegistered = true;
      } else {
         service.reloadConfig();
      }

      for (Player online : Bukkit.getOnlinePlayers()) {
         service.loadPlayer(online);
      }

      AfkCommand afkCommand = new AfkCommand();
      PluginCommand command = plugin.getCommand("afk");
      if (command == null) {
         plugin.getLogger().warning("[AFK] Command /afk is missing from plugin.yml");
      } else {
         command.setExecutor(afkCommand);
         command.setDescription("Toggle AFK status");
      }

      plugin.getLogger().info("[AFK] AFK status system initialized (idle=" + service.getTimeToAfkMs() + "ms).");
   }
}
