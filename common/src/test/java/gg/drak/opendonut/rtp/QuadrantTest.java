package gg.drak.opendonut.rtp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

class QuadrantTest {
    private static final int CENTER_X = 250;
    private static final int CENTER_Z = -1_000;
    private static final int MIN = 500;
    private static final int MAX = 10_000;

    @Test
    void squarePicksStayInTheirQuadrantAndRing() {
        SplittableRandom random = new SplittableRandom(1);
        for (Quadrant quadrant : Quadrant.values()) {
            for (int i = 0; i < 5_000; i++) {
                int[] xz = quadrant.pick(CENTER_X, CENTER_Z, MIN, MAX, false, random);
                int dx = xz[0] - CENTER_X;
                int dz = xz[1] - CENTER_Z;
                assertTrue(quadrant.contains(dx, dz), quadrant + " picked " + dx + "," + dz);
                int chebyshev = Math.max(Math.abs(dx), Math.abs(dz));
                assertTrue(chebyshev >= MIN && chebyshev <= MAX, "out of ring: " + dx + "," + dz);
            }
        }
    }

    @Test
    void circlePicksStayInTheirQuadrantAndRing() {
        SplittableRandom random = new SplittableRandom(2);
        for (Quadrant quadrant : Quadrant.values()) {
            for (int i = 0; i < 5_000; i++) {
                int[] xz = quadrant.pick(CENTER_X, CENTER_Z, MIN, MAX, true, random);
                int dx = xz[0] - CENTER_X;
                int dz = xz[1] - CENTER_Z;
                assertTrue(quadrant.contains(dx, dz), quadrant + " picked " + dx + "," + dz);
                double distance = Math.sqrt((double) dx * dx + (double) dz * dz);
                // Truncating each axis to a whole block can shave up to ~1.5 blocks off the radius.
                assertTrue(distance >= MIN - 2 && distance <= MAX, "out of ring: " + dx + "," + dz);
            }
        }
    }

    @Test
    void everyQuadrantIsReachedAndSignsAreDistinct() {
        assertEquals(4, Quadrant.values().length);
        for (Quadrant quadrant : Quadrant.values()) {
            assertTrue(quadrant.contains(quadrant.getSignX(), quadrant.getSignZ()));
            for (Quadrant other : Quadrant.values()) {
                if (other != quadrant) {
                    assertTrue(!other.contains(quadrant.getSignX(), quadrant.getSignZ()));
                }
            }
        }
    }

    @Test
    void parsesIdsCompassNamesAndSpacing() {
        assertEquals(Quadrant.PLUS_X_PLUS_Z, Quadrant.parse("+x+z"));
        assertEquals(Quadrant.PLUS_X_MINUS_Z, Quadrant.parse("+X -Z"));
        assertEquals(Quadrant.MINUS_X_MINUS_Z, Quadrant.parse("north-west"));
        assertEquals(Quadrant.MINUS_X_PLUS_Z, Quadrant.parse("sw"));
        assertEquals(Quadrant.PLUS_X_PLUS_Z, Quadrant.parse("southeast"));
        assertNull(Quadrant.parse("+x"));
        assertNull(Quadrant.parse(null));
    }
}
