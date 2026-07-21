package gg.drak.opendonut.stats;

import gg.drak.opendonut.DonutSMPCore;

public final class VanillaStatsConfig {
   private VanillaStatsConfig() {
   }

   public static boolean useProgressionVanillaStats() {
      DonutSMPCore core = DonutSMPCore.getInstance();
      return core != null && core.getConfig().getBoolean("progression.use-vanilla-stats", false);
   }

   public static boolean useCollectionsVanillaStats() {
      DonutSMPCore core = DonutSMPCore.getInstance();
      return core != null && core.getConfig().getBoolean("collections.use-vanilla-stats", false);
   }
}
