package gg.drak.opendonut.pacifism;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.commands.CommandSupport;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class PacifismBootstrap {
   private static final String[] COMMANDS = {"togglepvp"};
   private static boolean listenersRegistered;

   private PacifismBootstrap() {
   }

   public static void resetForPluginReload() {
      listenersRegistered = false;
   }

   public static void register(JavaPlugin plugin) {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null || !core.isFeatureEnabled("features.pacifism-enabled")) {
         CommandSupport.bindDisabled(plugin, COMMANDS);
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
      CommandSupport.bind(plugin, "togglepvp", command, command);

      plugin.getLogger().info("[Pacifism] Ready — /togglepvp (/tpvp) enabled.");
   }
}
