package gg.drak.opendonut.store;

import gg.drak.opendonut.commands.CommandSupport;
import gg.drak.opendonut.menu.YamlMenuBootstrap;
import gg.drak.opendonut.menu.YamlMenuConfig;
import org.bukkit.plugin.java.JavaPlugin;

public final class StoreBootstrap {
   private static YamlMenuConfig config;

   private StoreBootstrap() {
   }

   public static void register(JavaPlugin plugin) {
      if (!plugin.getConfig().getBoolean("commands.store", true)) {
         CommandSupport.bindDisabled(plugin, "store");
         plugin.getLogger().info("[Store] /store is disabled in config.");
         return;
      }

      config = YamlMenuConfig.loadStore(plugin);
      YamlMenuBootstrap.ensureListener(plugin);

      StoreCommand command = new StoreCommand();
      CommandSupport.bind(plugin, "store", command, command);
      plugin.getLogger().info("[Store] /store GUI ready (" + config.getFile().getName() + ").");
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
