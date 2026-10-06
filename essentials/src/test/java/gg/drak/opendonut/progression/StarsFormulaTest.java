package gg.drak.opendonut.progression;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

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
        assertTrue(StarsFormula.starsFromTotalXp(requiredXp - 1.0D, MULTIPLIER, BASE, MAX_NEEDED) < targetStars);
    }

    @Test
    void costsGrowLinearlyThenCap() {
        assertEquals(500.0D, StarsFormula.costForNextStar(0L, MULTIPLIER, BASE, MAX_NEEDED));
        assertEquals(750.0D, StarsFormula.costForNextStar(1L, MULTIPLIER, BASE, MAX_NEEDED));
        assertEquals(5000.0D, StarsFormula.costForNextStar(100L, MULTIPLIER, BASE, MAX_NEEDED));
        assertEquals(1250.0D, StarsFormula.xpRequiredForStars(2L, MULTIPLIER, BASE, MAX_NEEDED));
        assertEquals(2L, StarsFormula.starsFromTotalXp(1250.0D, MULTIPLIER, BASE, MAX_NEEDED));
        assertEquals(1L, StarsFormula.starsFromTotalXp(1249.0D, MULTIPLIER, BASE, MAX_NEEDED));
    }
}
