package gg.drak.opendonut.community;

import gg.drak.opendonut.commands.CommandSupport;
import gg.drak.opendonut.leaderboards.gui.LeaderboardGuiBootstrap;
import org.bukkit.plugin.java.JavaPlugin;

public final class CommunityGoalsBootstrap {
   private static boolean listenersRegistered;

   private CommunityGoalsBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      CommunityGoalsService service = CommunityGoalsService.getInstance();
      if (!listenersRegistered || service == null) {
         service = new CommunityGoalsService(plugin, new CommunityGoalsRepository());
         plugin.getServer().getPluginManager().registerEvents(new CommunityGoalsListener(service), plugin);
         plugin.getServer().getPluginManager().registerEvents(new CommunityGoalInfoGuiListener(), plugin);
         LeaderboardGuiBootstrap.ensureRegistered(plugin);
         listenersRegistered = true;
      }

      CommunityGoalsCommand command = new CommunityGoalsCommand(service);
      CommandSupport.bind(plugin, "community", command, command);
      plugin.getLogger().info("[CommunityGoals] Community goals initialized.");
   }

   public static void resetForPluginReload() {
      listenersRegistered = false;
      CommunityGoalsService service = CommunityGoalsService.getInstance();
      if (service != null) {
         service.shutdown();
      }
      CommunityGoalsService.clearInstance();
   }
}
