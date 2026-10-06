package gg.drak.opendonut.core;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * Companion plugin that ships vendored helpers which are not published to Maven
 * Central (FastBoard, FoliaLib, SignGUI, ConfigUpdater) for other plugins to use.
 */
public final class OpenDonutLibsPlugin extends JavaPlugin {
   private static OpenDonutLibsPlugin instance;

   @Override
   public void onEnable() {
      instance = this;
   }

   @Override
   public void onDisable() {
      instance = null;
   }

   public static OpenDonutLibsPlugin getInstance() {
      return instance;
   }
}
