package gg.drak.opendonut.claims;

import gg.drak.opendonut.DonutSMPCore;
import java.lang.reflect.Method;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class ClaimsBootstrap {
   private static final String[] CLAIM_COMMANDS = {
      "claim", "unclaim", "lands", "land", "l", "map", "nations", "nation", "n", "wars", "war"
   };

   private ClaimsBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.isFeatureEnabled("features.claims-enabled")) {
         unregisterClaimsCommands(core);
         plugin.getLogger().info("[Claims] Claims module disabled.");
         return;
      }

      ClaimsConfig.ensureDefaults(plugin);
      ClaimsConfig config = ClaimsConfig.load(plugin);
      ClaimsRepository repository = new ClaimsRepository();
      new ClaimsService(repository, config);
      new NationService(repository);
      new WarService(repository);
      RentService rentService = new RentService(repository);

      plugin.getServer().getPluginManager().registerEvents(new ClaimsProtectionListener(), plugin);
      plugin.getServer().getPluginManager().registerEvents(new ClaimsGuiListener(), plugin);

      bind(plugin, "claim", new ClaimCommand(), new ClaimCommand());
      bind(plugin, "unclaim", new UnclaimCommand(), new UnclaimCommand());
      LandsCommand landsCommand = new LandsCommand(rentService);
      bind(plugin, "lands", landsCommand, landsCommand);
      bind(plugin, "land", landsCommand, landsCommand);
      bind(plugin, "l", landsCommand, landsCommand);
      bind(plugin, "map", new MapCommand(), new MapCommand());
      NationsCommand nationsCommand = new NationsCommand();
      bind(plugin, "nations", nationsCommand, nationsCommand);
      bind(plugin, "nation", nationsCommand, nationsCommand);
      bind(plugin, "n", nationsCommand, nationsCommand);
      WarsCommand warsCommand = new WarsCommand();
      bind(plugin, "wars", warsCommand, warsCommand);
      bind(plugin, "war", warsCommand, warsCommand);

      plugin.getLogger().info("[Claims] Lands-style claims module initialized.");
   }

   private static void unregisterClaimsCommands(DonutSMPCore core) {
      if (core == null) {
         return;
      }
      try {
         Method method = DonutSMPCore.class.getDeclaredMethod("unregisterCommand", String[].class);
         method.setAccessible(true);
         method.invoke(core, (Object) CLAIM_COMMANDS);
      } catch (ReflectiveOperationException exception) {
         core.getLogger().warning("[Claims] Failed to unregister commands: " + exception.getMessage());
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
         plugin.getLogger().warning("[Claims] Command /" + name + " is missing from plugin.yml");
         return;
      }
      command.setExecutor(executor);
      if (tabCompleter != null) {
         command.setTabCompleter(tabCompleter);
      }
   }
}
