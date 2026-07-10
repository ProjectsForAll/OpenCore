package gg.drak.opendonut.teleport;

import gg.drak.opendonut.DonutSMPCore;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Shared teleport warmup (stand-still countdown) duration.
 * Reads {@code tpa.teleport-countdown}; {@code 0} or below disables warmup.
 */
public final class TeleportWarmup {
   public static final String CONFIG_PATH = "tpa.teleport-countdown";
   public static final int DEFAULT_SECONDS = 5;

   private TeleportWarmup() {
   }

   public static int getSeconds() {
      JavaPlugin plugin = DonutSMPCore.getInstance();
      if (plugin == null) {
         return DEFAULT_SECONDS;
      }
      return Math.max(0, plugin.getConfig().getInt(CONFIG_PATH, DEFAULT_SECONDS));
   }

   public static boolean isEnabled() {
      return getSeconds() > 0;
   }
}
