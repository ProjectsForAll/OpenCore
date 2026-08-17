package gg.drak.opendonut.karma;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.commands.CommandSupport;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class KarmaBootstrap {
   private static final String[] COMMANDS = {"wb", "gg"};
   private static boolean listenersRegistered;

   private KarmaBootstrap() {
   }

   public static void resetForPluginReload() {
      listenersRegistered = false;
   }

   public static void register(JavaPlugin plugin) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.isFeatureEnabled("features.karma-enabled")) {
         CommandSupport.bindDisabled(plugin, COMMANDS);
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
      CommandSupport.bind(plugin, "wb", wbCommand, wbCommand);
      CommandSupport.bind(plugin, "gg", ggCommand, ggCommand);

      plugin.getLogger().info("[Karma] Karma system initialized.");
   }
}
