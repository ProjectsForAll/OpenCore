package gg.drak.opendonut.serversettings;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.collections.CollectionsBootstrap;
import gg.drak.opendonut.collections.CollectionsService;
import gg.drak.opendonut.karma.KarmaBootstrap;
import gg.drak.opendonut.progression.ProgressionBootstrap;
import gg.drak.opendonut.recipes.RecipesBootstrap;
import gg.drak.opendonut.stats.VanillaCollectionsSync;
import gg.drak.opendonut.stats.VanillaProgressionSync;
import java.lang.reflect.Method;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Hot-applies boolean config toggles without requiring a server restart.
 */
public final class ServerSettingsService {
   private static ServerSettingsService instance;

   private final JavaPlugin plugin;

   public ServerSettingsService(JavaPlugin plugin) {
      this.plugin = plugin;
      instance = this;
   }

   public static ServerSettingsService getInstance() {
      return instance;
   }

   public boolean get(ServerSetting setting) {
      return this.plugin.getConfig().getBoolean(setting.path(), setting.defaultValue());
   }

   public boolean toggle(ServerSetting setting) {
      boolean next = !this.get(setting);
      this.set(setting, next);
      return next;
   }

   public void set(ServerSetting setting, boolean value) {
      FileConfiguration config = this.plugin.getConfig();
      config.set(setting.path(), value);
      this.plugin.saveConfig();
      this.apply(setting, value);
   }

   private void apply(ServerSetting setting, boolean value) {
      String path = setting.path();

      if (path.startsWith("collections.")) {
         CollectionsService service = CollectionsService.getInstance();
         if (service != null) {
            service.reloadConfig();
         }
      }

      if ("progression.use-vanilla-stats".equals(path) && value) {
         this.syncProgressionOnline();
      }
      if ("collections.use-vanilla-stats".equals(path) && value) {
         this.syncCollectionsOnline();
      }

      if (path.startsWith("features.")) {
         this.reloadLegacyFeatures();
         if ("features.progression-enabled".equals(path)) {
            ProgressionBootstrap.register(this.plugin);
         } else if ("features.collections-enabled".equals(path)) {
            CollectionsBootstrap.register(this.plugin);
         } else if ("features.recipes-enabled".equals(path)) {
            RecipesBootstrap.register(this.plugin);
         } else if ("features.karma-enabled".equals(path)) {
            KarmaBootstrap.register(this.plugin);
         }
      }

      // worth.* / chat-stars / chat-hover and other flags are read live from getConfig().
   }

   private void syncProgressionOnline() {
      for (Player online : Bukkit.getOnlinePlayers()) {
         Player target = online;
         Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
            var values = VanillaProgressionSync.compute(target);
            Bukkit.getScheduler().runTask(this.plugin, () -> VanillaProgressionSync.apply(target, values));
         });
      }
   }

   private void syncCollectionsOnline() {
      for (Player online : Bukkit.getOnlinePlayers()) {
         Player target = online;
         Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
            var totals = VanillaCollectionsSync.compute(target);
            Bukkit.getScheduler().runTask(this.plugin, () -> VanillaCollectionsSync.apply(target, totals));
         });
      }
   }

   private void reloadLegacyFeatures() {
      try {
         Class<?> type = Class.forName("skido.KKKoOoOK");
         Method getInstance = type.getMethod("getInstance");
         Object manager = getInstance.invoke(null);
         if (manager != null) {
            Method reload = manager.getClass().getMethod("reloadFeatures");
            reload.invoke(manager);
         }
      } catch (ReflectiveOperationException exception) {
         DonutSMPCore core = DonutSMPCore.getInstance();
         if (core != null) {
            core.getLogger().warning("[ServerSettings] reloadFeatures failed: " + exception.getMessage());
         }
      }
   }
}
