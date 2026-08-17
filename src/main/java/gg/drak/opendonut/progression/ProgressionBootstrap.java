package gg.drak.opendonut.progression;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.commands.CommandSupport;
import gg.drak.opendonut.stats.FixStatsCommand;
import gg.drak.opendonut.stats.ProgSyncStatsCommand;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class ProgressionBootstrap {
   private static final String[] PROGRESSION_COMMANDS = {
      "progression", "progressionleaderboard", "progsyncstats", "fixstats"
   };

   private static BukkitTask saveTask;
   private static boolean listenersRegistered;

   private ProgressionBootstrap() {
   }

   public static void resetForPluginReload() {
      listenersRegistered = false;
      cancelSaveTask();
   }

   public static void register(JavaPlugin plugin) {
      ProgressionConfig.reload();

      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.isFeatureEnabled("features.progression-enabled")) {
         CommandSupport.bindDisabled(plugin, PROGRESSION_COMMANDS);
         cancelSaveTask();
         plugin.getLogger().info("[Progression] Disabled via features.progression-enabled.");
         return;
      }

      ProgressionService service = ProgressionService.getInstance();
      if (!listenersRegistered || service == null) {
         ProgressionRepository repository = new ProgressionRepository();
         service = new ProgressionService(plugin, repository);

         plugin.getServer().getPluginManager().registerEvents(new ProgressionListener(service), plugin);
         plugin.getServer().getPluginManager().registerEvents(new ProgressionGuiListener(), plugin);
         plugin.getServer().getPluginManager().registerEvents(new ProgressionLeaderboardGuiListener(), plugin);
         gg.drak.opendonut.leaderboards.gui.LeaderboardGuiBootstrap.ensureRegistered(plugin);
         listenersRegistered = true;
      }

      for (Player online : Bukkit.getOnlinePlayers()) {
         service.load(online.getUniqueId(), online.getName());
      }

      ProgressionCommand command = new ProgressionCommand(service);
      CommandSupport.bind(plugin, "progression", command, command);

      ProgressionLeaderboardCommand leaderboardCommand = new ProgressionLeaderboardCommand();
      CommandSupport.bind(plugin, "progressionleaderboard", leaderboardCommand, leaderboardCommand);

      ProgSyncStatsCommand syncCommand = new ProgSyncStatsCommand();
      CommandSupport.bind(plugin, "progsyncstats", syncCommand, syncCommand);

      FixStatsCommand fixStatsCommand = new FixStatsCommand();
      CommandSupport.bind(plugin, "fixstats", fixStatsCommand, fixStatsCommand);

      cancelSaveTask();
      saveTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, service::saveDirtyPlayers, 400L, 400L);

      plugin.getLogger().info("[Progression] Cosmetic progression module initialized.");
   }

   private static void cancelSaveTask() {
      if (saveTask != null) {
         saveTask.cancel();
         saveTask = null;
      }
   }
}
