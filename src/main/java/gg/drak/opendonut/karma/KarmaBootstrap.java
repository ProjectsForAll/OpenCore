package gg.drak.opendonut.karma;

import gg.drak.opendonut.DonutSMPCore;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandMap;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class KarmaBootstrap {
   private static final String[] COMMANDS = {"wb", "gg"};
   private static boolean listenersRegistered;

   private KarmaBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.isFeatureEnabled("features.karma-enabled")) {
         unregister(core);
         plugin.getLogger().info("[Karma] Disabled via features.karma-enabled.");
         return;
      }

      KarmaService service = KarmaService.getInstance();
      if (!listenersRegistered || service == null) {
         KarmaRepository repository = new KarmaRepository();
         service = new KarmaService(core, repository);

         plugin.getServer().getPluginManager().registerEvents(new KarmaListener(service), plugin);
         plugin.getServer().getPluginManager().registerEvents(new KarmaToggleGuiListener(), plugin);
         plugin.getServer().getPluginManager().registerEvents(new KarmaStatsGuiListener(), plugin);
         listenersRegistered = true;
      } else {
         service.reloadConfig();
      }

      for (Player online : Bukkit.getOnlinePlayers()) {
         service.loadPlayer(online.getUniqueId());
      }

      WbCommand wbCommand = new WbCommand();
      GgCommand ggCommand = new GgCommand();
      bind(plugin, "wb", wbCommand, wbCommand);
      bind(plugin, "gg", ggCommand, ggCommand);

      plugin.getLogger().info("[Karma] Karma system initialized.");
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
         core.getLogger().warning("[Karma] Failed to unregister commands: " + exception.getMessage());
      }
   }

   private static void bind(JavaPlugin plugin, String name, Object executor, Object completer) {
      PluginCommand command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("[Karma] Command /" + name + " is missing from plugin.yml");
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
            "[Karma] Failed to re-register /" + command.getName() + " in command map: " + exception.getMessage()
         );
      }
   }
}
