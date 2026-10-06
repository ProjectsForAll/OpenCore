package gg.drak.opendonut.progression;

import gg.drak.opendonut.OpenDonut;
import lombok.experimental.UtilityClass;

/**
 * Derives a star level from total weighted progression XP. Stars are never stored, only
 * computed from total experience. The cost of star {@code n → n + 1} is
 * {@code min(max-needed, n * formula-multiplier + formula-base)}.
 */
@UtilityClass
public class StarsFormula {
    public static double formulaMultiplier() {
        return configured("progression.formula-multiplier", 250.0D);
    }

    public static double formulaBase() {
        return configured("progression.formula-base", 500.0D);
    }

    public static double maxNeeded() {
        return configured("progression.max-needed", 5000.0D);
    }

    /** XP cost to go from {@code stars} to {@code stars + 1}. */
    public static double costForNextStar(long stars) {
        return costForNextStar(stars, formulaMultiplier(), formulaBase(), maxNeeded());
    }

    static double costForNextStar(long stars, double multiplier, double base, double max) {
        long safe = Math.max(0L, stars);
        return Math.min(max, safe * multiplier + base);
    }

    /** Total weighted XP required to reach exactly {@code stars} (the sum of every earlier star's cost). */
    public static double xpRequiredForStars(long stars) {
        return xpRequiredForStars(stars, formulaMultiplier(), formulaBase(), maxNeeded());
    }

    static double xpRequiredForStars(long stars, double multiplier, double base, double max) {
        long safe = Math.max(0L, stars);
        if (safe == 0L) {
            return 0.0D;
        }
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
        return starsFromTotalXp(totalXp, formulaMultiplier(), formulaBase(), maxNeeded());
    }

    static long starsFromTotalXp(double totalXp, double multiplier, double base, double max) {
        double total = Math.max(0.0D, totalXp);
        if (total <= 0.0D) {
            return 0L;
        }
        long lo = 0L;
        // No fixed star ceiling: expand the range until it brackets the XP, without
        // overflowing for configurations where stars cost nothing.
        long hi = 1L;
        while (hi < Long.MAX_VALUE && xpRequiredForStars(hi, multiplier, base, max) <= total) {
            if (hi > Long.MAX_VALUE / 2L) {
                hi = Long.MAX_VALUE;
            } else {
                hi *= 2L;
            }
        }
        while (lo < hi) {
            long mid = (lo + hi + 1L) >>> 1;
            if (xpRequiredForStars(mid, multiplier, base, max) <= total) {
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

    /** Progress towards the next star, 0 to 1, rounded to two decimals. */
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

    private static double configured(String path, double fallback) {
        OpenDonut plugin = OpenDonut.getInstance();
        double value = plugin == null || plugin.getConf() == null ? fallback : plugin.getConf().decimal(path, fallback);
        return Double.isFinite(value) && value >= 0.0D ? value : fallback;
    }
}
