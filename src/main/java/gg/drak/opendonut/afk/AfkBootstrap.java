package gg.drak.opendonut.afk;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.commands.CommandSupport;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import skido.oOKKo0oOK;

public final class AfkBootstrap {
   private static boolean listenersRegistered;

   private AfkBootstrap() {
   }

   public static void resetForPluginReload() {
      listenersRegistered = false;
   }

   public static void register(JavaPlugin plugin) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.isFeatureEnabled("features.afk-enabled")) {
         plugin.getLogger().info("[AFK] Disabled via features.afk-enabled.");
         // Restore AFK zones GUI on /afk when status AFK is off but zones remain on.
         if (core != null && core.isFeatureEnabled("features.afk-zones-enabled")) {
            CommandSupport.bind(plugin, "afk", new oOKKo0oOK());
         } else {
            CommandSupport.bindDisabled(plugin, "afk");
         }
         return;
      }

      AfkService service = AfkService.getInstance();
      if (!listenersRegistered || service == null) {
         AfkRepository repository = new AfkRepository();
         service = new AfkService(core, repository);

         plugin.getServer().getPluginManager().registerEvents(new AfkListener(service), plugin);
         plugin.getServer().getPluginManager().registerEvents(new AfkStatsGuiListener(), plugin);
         listenersRegistered = true;
      } else {
         service.reloadConfig();
      }

      for (Player online : Bukkit.getOnlinePlayers()) {
         service.loadPlayer(online);
      }

      AfkCommand afkCommand = new AfkCommand();
      CommandSupport.bind(plugin, "afk", afkCommand);
      plugin.getLogger().info("[AFK] AFK status system initialized (idle=" + service.getTimeToAfkMs() + "ms).");
   }
}
