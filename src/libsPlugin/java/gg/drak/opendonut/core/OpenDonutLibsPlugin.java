package gg.drak.opendonut.core;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * Core library plugin for OpenDonut. Holds shaded third-party dependencies so the
 * main plugin jar stays slim and Paper can load this module first via {@code depend}.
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
