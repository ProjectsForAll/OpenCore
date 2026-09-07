package gg.drak.opendonut.stats;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StarsFormulaTest {
   private static final double MULTIPLIER = 250.0D;
   private static final double BASE = 500.0D;
   private static final double MAX_NEEDED = 5000.0D;

   @Test
   void nonPositiveExperienceProducesZeroStars() {
      assertEquals(0L, StarsFormula.starsFromTotalXp(-1.0D, MULTIPLIER, BASE, MAX_NEEDED));
      assertEquals(0L, StarsFormula.starsFromTotalXp(0.0D, MULTIPLIER, BASE, MAX_NEEDED));
      assertEquals(0L, StarsFormula.starsFromTotalXp(Double.NaN, MULTIPLIER, BASE, MAX_NEEDED));
   }

   @Test
   void starCalculationIsNotCappedAtOneMillionStars() {
      long targetStars = 1_000_001L;
      double requiredXp = StarsFormula.xpRequiredForStars(targetStars, MULTIPLIER, BASE, MAX_NEEDED);

      assertEquals(targetStars, StarsFormula.starsFromTotalXp(requiredXp, MULTIPLIER, BASE, MAX_NEEDED));
      assertTrue(
         StarsFormula.starsFromTotalXp(requiredXp - 1.0D, MULTIPLIER, BASE, MAX_NEEDED) < targetStars
      );
   }
}
