package gg.drak.opendonut.progression;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.stats.FixStatsCommand;
import gg.drak.opendonut.stats.ProgSyncStatsCommand;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandMap;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class ProgressionBootstrap {
   private static final String[] PROGRESSION_COMMANDS = {
      "progression", "prog", "progressionleaderboard", "progleaderboard", "progboard", "plb", "progressionlb",
      "progsyncstats", "fixstats"
   };

   private static BukkitTask saveTask;
   private static boolean listenersRegistered;

   private ProgressionBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.isFeatureEnabled("features.progression-enabled")) {
         unregisterProgressionCommands(core);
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
      bind(plugin, "progression", command, command);

      ProgressionLeaderboardCommand leaderboardCommand = new ProgressionLeaderboardCommand();
      bind(plugin, "progressionleaderboard", leaderboardCommand, leaderboardCommand);

      ProgSyncStatsCommand syncCommand = new ProgSyncStatsCommand();
      bind(plugin, "progsyncstats", syncCommand, syncCommand);

      FixStatsCommand fixStatsCommand = new FixStatsCommand();
      bind(plugin, "fixstats", fixStatsCommand, fixStatsCommand);

      cancelSaveTask();
      saveTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, service::saveDirtyPlayers, 400L, 400L);

      plugin.getLogger().info("[Progression] Cosmetic progression module initialized.");
   }

   private static void unregisterProgressionCommands(DonutSMPCore core) {
      if (core == null) {
         return;
      }
      try {
         Method method = DonutSMPCore.class.getDeclaredMethod("unregisterCommand", String[].class);
         method.setAccessible(true);
         method.invoke(core, (Object) PROGRESSION_COMMANDS);
      } catch (ReflectiveOperationException exception) {
         core.getLogger().warning("[Progression] Failed to unregister commands: " + exception.getMessage());
      }
   }

   private static void cancelSaveTask() {
      if (saveTask != null) {
         saveTask.cancel();
         saveTask = null;
      }
   }

   private static void bind(
      JavaPlugin plugin,
      String name,
      org.bukkit.command.CommandExecutor executor,
      org.bukkit.command.TabCompleter tabCompleter
   ) {
      PluginCommand command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("[Progression] Command /" + name + " is missing from plugin.yml");
         return;
      }
      command.setExecutor(executor);
      if (tabCompleter != null) {
         command.setTabCompleter(tabCompleter);
      }
      ensureInCommandMap(plugin, command);
   }

   private static void ensureInCommandMap(JavaPlugin plugin, PluginCommand command) {
      try {
         Field commandMapField = Bukkit.getServer().getClass().getDeclaredField("commandMap");
         commandMapField.setAccessible(true);
         CommandMap commandMap = (CommandMap) commandMapField.get(Bukkit.getServer());
         commandMap.register(plugin.getDescription().getName().toLowerCase(), command);
      } catch (ReflectiveOperationException exception) {
         plugin.getLogger().warning(
            "[Progression] Failed to re-register /" + command.getName() + " in command map: " + exception.getMessage()
         );
      }
   }
}
