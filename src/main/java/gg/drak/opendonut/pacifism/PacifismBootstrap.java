package gg.drak.opendonut.pacifism;

import gg.drak.opendonut.DonutSMPCore;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandMap;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class PacifismBootstrap {
   private static final String[] COMMANDS = {"togglepvp", "tpvp", "pvp"};
   private static boolean listenersRegistered;

   private PacifismBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.isFeatureEnabled("features.pacifism-enabled")) {
         unregister(core);
         plugin.getLogger().info("[Pacifism] Disabled via features.pacifism-enabled.");
         return;
      }

      PacifismService service = PacifismService.getInstance();
      if (!listenersRegistered || service == null) {
         PacifismRepository repository = new PacifismRepository();
         service = new PacifismService(core, repository);
         plugin.getServer().getPluginManager().registerEvents(new PacifismListener(service), plugin);
         listenersRegistered = true;
      } else {
         service.reloadConfig();
      }

      for (Player online : Bukkit.getOnlinePlayers()) {
         service.loadPlayer(online.getUniqueId());
      }

      TogglePvpCommand command = new TogglePvpCommand();
      bind(plugin, "togglepvp", command, command);

      plugin.getLogger().info("[Pacifism] Ready — /togglepvp (/tpvp) enabled.");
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
         core.getLogger().warning("[Pacifism] Failed to unregister commands: " + exception.getMessage());
      }
   }

   private static void bind(JavaPlugin plugin, String name, Object executor, Object completer) {
      PluginCommand command = plugin.getCommand(name);
      if (command == null) {
         plugin.getLogger().warning("[Pacifism] Command /" + name + " is missing from plugin.yml");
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
            "[Pacifism] Failed to re-register /" + command.getName() + " in command map: " + exception.getMessage()
         );
      }
   }
}
