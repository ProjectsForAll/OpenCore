package gg.drak.opendonut.guide;

import gg.drak.opendonut.commands.CommandSupport;
import gg.drak.opendonut.menu.YamlMenuBootstrap;
import gg.drak.opendonut.menu.YamlMenuConfig;
import org.bukkit.plugin.java.JavaPlugin;

public final class GuideBootstrap {
   private static YamlMenuConfig config;

   private GuideBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      if (!plugin.getConfig().getBoolean("commands.guide", true)) {
         CommandSupport.bindDisabled(plugin, "guide");
         plugin.getLogger().info("[Guide] /guide is disabled in config.");
         return;
      }

      config = YamlMenuConfig.loadGuide(plugin);
      YamlMenuBootstrap.ensureListener(plugin);

      GuideCommand command = new GuideCommand();
      CommandSupport.bind(plugin, "guide", command, command);
      plugin.getLogger().info("[Guide] /guide GUI ready (" + config.getFile().getName() + ").");
   }

   public static YamlMenuConfig getConfig() {
      return config;
   }

   public static void reload() {
      if (config != null) {
         config.reload();
      }
   }
}
