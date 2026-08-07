package gg.drak.opendonut.database;

import gg.drak.opendonut.DonutSMPCore;

/**
 * Active season id from {@code database.season} (default {@code 1}).
 */
public final class SeasonConfig {
   public static final int DEFAULT_SEASON = 1;

   private SeasonConfig() {
   }

   public static int current() {
      DonutSMPCore core = DonutSMPCore.getInstance();
      if (core == null) {
         return DEFAULT_SEASON;
      }
      return Math.max(1, core.getConfig().getInt("database.season", DEFAULT_SEASON));
   }
}
