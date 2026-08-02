package gg.drak.opendonut.collections;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.commands.CommandSupport;
import gg.drak.opendonut.stats.CollSyncStatsCommand;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class CollectionsBootstrap {
   private static final String[] COMMANDS = {
      "collections", "collectionsleaderboard", "collsyncstats"
   };
   private static boolean listenersRegistered;

   private CollectionsBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.isFeatureEnabled("features.collections-enabled")) {
         CommandSupport.bindDisabled(plugin, COMMANDS);
         plugin.getLogger().info("[Collections] Collections system is disabled via features.collections-enabled.");
         return;
      }

      CollectionsService service = CollectionsService.getInstance();
      if (!listenersRegistered || service == null) {
         CollectionsConfig config = CollectionsConfig.load();
         CollectionsRepository repository = new CollectionsRepository();
         service = new CollectionsService(repository, config);

         plugin.getServer().getPluginManager().registerEvents(new CollectionsListener(service, config), plugin);
         plugin.getServer().getPluginManager().registerEvents(new CollectionsPlayerListener(), plugin);
         plugin.getServer().getPluginManager().registerEvents(new CollectionsGuiListener(), plugin);
         plugin.getServer().getPluginManager().registerEvents(new CollectionsLeaderboardGuiListener(), plugin);
         gg.drak.opendonut.leaderboards.gui.LeaderboardGuiBootstrap.ensureRegistered(plugin);
         listenersRegistered = true;
      } else {
         service.reloadConfig();
      }

      for (Player online : Bukkit.getOnlinePlayers()) {
         service.loadPlayer(online.getUniqueId());
      }

      CollectionsCommand command = new CollectionsCommand();
      CommandSupport.bind(plugin, "collections", command, command);

      CollectionsLeaderboardCommand leaderboardCommand = new CollectionsLeaderboardCommand();
      CommandSupport.bind(plugin, "collectionsleaderboard", leaderboardCommand, leaderboardCommand);

      CollSyncStatsCommand syncCommand = new CollSyncStatsCommand();
      CommandSupport.bind(plugin, "collsyncstats", syncCommand, syncCommand);

      plugin.getLogger().info("[Collections] Initialized " + service.getConfig().totalCollections() + " collection definitions.");
   }
}
