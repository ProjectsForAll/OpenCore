package gg.drak.opendonut.stats;

import gg.drak.opendonut.DonutSMPCore;

/**
 * Derives star level from total weighted progression XP.
 * Stars are never stored — only computed from total experience.
 */
public final class StarsFormula {
   private StarsFormula() {
   }

   public static double formulaMultiplier() {
      DonutSMPCore core = DonutSMPCore.getInstance();
      return core == null ? 250.0D : core.getConfig().getDouble("progression.formula-multiplier", 250.0D);
   }

   public static double formulaBase() {
      DonutSMPCore core = DonutSMPCore.getInstance();
      return core == null ? 500.0D : core.getConfig().getDouble("progression.formula-base", 500.0D);
   }

   public static double maxNeeded() {
      DonutSMPCore core = DonutSMPCore.getInstance();
      return core == null ? 5000.0D : core.getConfig().getDouble("progression.max-needed", 5000.0D);
   }

   /** XP cost to go from {@code stars} → {@code stars + 1}. */
   public static double costForNextStar(long stars) {
      long safe = Math.max(0L, stars);
      return Math.min(maxNeeded(), safe * formulaMultiplier() + formulaBase());
   }

   /** Total weighted XP required to reach exactly {@code stars} (sum of prior level costs). */
   public static double xpRequiredForStars(long stars) {
      long safe = Math.max(0L, stars);
      if (safe == 0L) {
         return 0.0D;
      }

      double multiplier = formulaMultiplier();
      double base = formulaBase();
      double max = maxNeeded();
      double total = 0.0D;

      // cost(i) = min(max, i*mult + base). Once capped, remaining levels cost `max` each.
      long capStart = 0L;
      if (multiplier > 0.0D) {
         capStart = (long) Math.ceil(Math.max(0.0D, (max - base) / multiplier));
      }

      long linearEnd = Math.min(safe, capStart);
      for (long i = 0L; i < linearEnd; i++) {
         total += i * multiplier + base;
      }
      if (safe > capStart) {
         total += (safe - capStart) * max;
      }
      return total;
   }

   public static long starsFromTotalXp(double totalXp) {
      double total = Math.max(0.0D, totalXp);
      if (total <= 0.0D) {
         return 0L;
      }

      long lo = 0L;
      long hi = 1_000_000L;
      while (lo < hi) {
         long mid = (lo + hi + 1L) >>> 1;
         if (xpRequiredForStars(mid) <= total) {
            lo = mid;
         } else {
            hi = mid - 1L;
         }
      }
      return lo;
   }

   public static double xpIntoCurrentStar(double totalXp) {
      long stars = starsFromTotalXp(totalXp);
      return Math.max(0.0D, Math.max(0.0D, totalXp) - xpRequiredForStars(stars));
   }

   public static double progressToNextStar(double totalXp) {
      long stars = starsFromTotalXp(totalXp);
      double needed = costForNextStar(stars);
      if (needed <= 0.0D) {
         return 0.0D;
      }
      double raw = xpIntoCurrentStar(totalXp) / needed;
      raw = Math.max(0.0D, Math.min(1.0D, raw));
      return Math.round(raw * 100.0D) / 100.0D;
   }
}
