package gg.drak.opendonut.back;

import gg.drak.opendonut.DonutSMPCore;

public final class BackConfig {
   public static final int DEFAULT_HISTORY_SIZE = 5;

   private BackConfig() {
   }

   /** Number of back locations kept per player; at least 1. */
   public static int historySize() {
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      if (plugin == null) {
         return DEFAULT_HISTORY_SIZE;
      }
      int configured = plugin.getConfig().getInt("back.history-size", DEFAULT_HISTORY_SIZE);
      return Math.max(1, configured);
   }
}
