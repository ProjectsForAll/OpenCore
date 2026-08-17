package gg.drak.opendonut.claims;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.commands.CommandSupport;
import org.bukkit.plugin.java.JavaPlugin;

public final class ClaimsBootstrap {
   private static final String[] CLAIM_COMMANDS = {
      "claim", "unclaim", "lands", "map", "nations", "wars"
   };
   private static boolean listenersRegistered;
   private static RentService rentService;

   private ClaimsBootstrap() {
   }

   public static void resetForPluginReload() {
      listenersRegistered = false;
      rentService = null;
   }

   public static void register(JavaPlugin plugin) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.isFeatureEnabled("features.claims-enabled")) {
         CommandSupport.bindDisabled(plugin, CLAIM_COMMANDS);
         plugin.getLogger().info("[Claims] Claims module disabled.");
         return;
      }

      ClaimsConfig.ensureDefaults(plugin);
      ClaimsConfig config = ClaimsConfig.load(plugin);
      if (!listenersRegistered || ClaimsService.getInstance() == null) {
         ClaimsRepository repository = new ClaimsRepository();
         new ClaimsService(repository, config);
         new NationService(repository);
         new WarService(repository);
         rentService = new RentService(repository);
         new ClaimEconomyService(plugin, repository, config);
      }

      if (plugin instanceof DonutSMPCore corePlugin) {
         ClaimWebMapHook.register(corePlugin);
      }

      if (!listenersRegistered) {
         plugin.getServer().getPluginManager().registerEvents(new ClaimsProtectionListener(), plugin);
         plugin.getServer().getPluginManager().registerEvents(new ClaimsGuiListener(), plugin);
         listenersRegistered = true;
      }

      CommandSupport.bind(plugin, "claim", new ClaimCommand(), new ClaimCommand());
      CommandSupport.bind(plugin, "unclaim", new UnclaimCommand(), new UnclaimCommand());
      LandsCommand landsCommand = new LandsCommand(rentService);
      CommandSupport.bind(plugin, "lands", landsCommand, landsCommand);
      CommandSupport.bind(plugin, "map", new MapCommand(), new MapCommand());
      NationsCommand nationsCommand = new NationsCommand();
      CommandSupport.bind(plugin, "nations", nationsCommand, nationsCommand);
      WarsCommand warsCommand = new WarsCommand();
      CommandSupport.bind(plugin, "wars", warsCommand, warsCommand);

      plugin.getLogger().info("[Claims] Lands-style claims module initialized.");
   }
}
