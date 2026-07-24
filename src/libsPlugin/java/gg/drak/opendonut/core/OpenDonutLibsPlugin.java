package gg.drak.opendonut.core;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * Core library plugin for OpenDonut. Declares Maven dependencies via Spigot's
 * {@code libraries:} loader and ships a few vendored helpers (FoliaLib, SignGUI,
 * FastBoard, ConfigUpdater) that are not downloaded that way.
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
