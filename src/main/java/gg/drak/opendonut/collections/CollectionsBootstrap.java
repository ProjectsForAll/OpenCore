package gg.drak.opendonut.collections;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.stats.CollSyncStatsCommand;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class CollectionsBootstrap {
   private static boolean listenersRegistered;

   private CollectionsBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (!core.isFeatureEnabled("features.collections-enabled")) {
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
      bind(plugin, "collections", command, command);

      CollectionsLeaderboardCommand leaderboardCommand = new CollectionsLeaderboardCommand();
      bind(plugin, "collectionsleaderboard", leaderboardCommand, leaderboardCommand);

      CollSyncStatsCommand syncCommand = new CollSyncStatsCommand();
      bind(plugin, "collsyncstats", syncCommand, syncCommand);

      plugin.getLogger().info("[Collections] Initialized " + service.getConfig().totalCollections() + " collection definitions.");
   }

   private static void bind(JavaPlugin plugin, String name, Object executor, Object completer) {
      PluginCommand command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("[Collections] Command /" + name + " is missing from plugin.yml");
         return;
      }

      if (executor instanceof org.bukkit.command.CommandExecutor commandExecutor) {
         command.setExecutor(commandExecutor);
      }
      if (completer instanceof org.bukkit.command.TabCompleter tabCompleter) {
         command.setTabCompleter(tabCompleter);
      }
   }
}
