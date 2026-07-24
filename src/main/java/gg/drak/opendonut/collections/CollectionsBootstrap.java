package gg.drak.opendonut.collections;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.stats.CollSyncStatsCommand;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandMap;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class CollectionsBootstrap {
   private static final String[] COMMANDS = {
      "collections", "collection", "col",
      "collectionsleaderboard", "collectionleaderboard", "colleaderboard", "clb", "collectionslb",
      "collsyncstats"
   };
   private static boolean listenersRegistered;

   private CollectionsBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.isFeatureEnabled("features.collections-enabled")) {
         unregister(core);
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

   private static void unregister(DonutSMPCore core) {
      if (core == null) {
         return;
      }
      try {
         Method method = DonutSMPCore.class.getDeclaredMethod("unregisterCommand", String[].class);
         method.setAccessible(true);
         method.invoke(core, (Object) COMMANDS);
      } catch (ReflectiveOperationException exception) {
         core.getLogger().warning("[Collections] Failed to unregister commands: " + exception.getMessage());
      }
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
            "[Collections] Failed to re-register /" + command.getName() + " in command map: " + exception.getMessage()
         );
      }
   }
}
