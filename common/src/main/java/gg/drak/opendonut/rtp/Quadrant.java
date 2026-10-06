package gg.drak.opendonut.rtp;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.random.RandomGenerator;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * One quarter of a destination's map, split at its center. In Minecraft +X is east and
 * +Z is south, so each quadrant also has a compass name.
 */
@Getter
@RequiredArgsConstructor
public enum Quadrant {
    PLUS_X_PLUS_Z("+x+z", "south-east", "se", 1, 1),
    PLUS_X_MINUS_Z("+x-z", "north-east", "ne", 1, -1),
    MINUS_X_MINUS_Z("-x-z", "north-west", "nw", -1, -1),
    MINUS_X_PLUS_Z("-x+z", "south-west", "sw", -1, 1);

    private final String id;
    private final String compass;
    private final String shortCompass;
    private final int signX;
    private final int signZ;

    /** Accepts {@code +x+z} (spaces ignored), {@code south-east} or {@code se}; null when unknown. */
    public static Quadrant parse(String input) {
        if (input == null) {
            return null;
        }
        String value = input.replace(" ", "").toLowerCase(Locale.ROOT);
        for (Quadrant quadrant : values()) {
            if (quadrant.id.equals(value) || quadrant.compass.equals(value) || quadrant.shortCompass.equals(value)
                    || quadrant.compass.replace("-", "").equals(value)) {
                return quadrant;
            }
        }
        return null;
    }

    public static Quadrant random() {
        Quadrant[] all = values();
        return all[ThreadLocalRandom.current().nextInt(all.length)];
    }

    /** Whether the offset from the center lies in this quadrant (axes count for both sides). */
    public boolean contains(double offsetX, double offsetZ) {
        return offsetX * signX >= 0 && offsetZ * signZ >= 0;
    }

    /**
     * A random {x, z} in this quadrant, at least {@code min} and at most {@code max} blocks
     * from the center: Chebyshev distance for a square, Euclidean for a circle.
     */
    public int[] pick(int centerX, int centerZ, int min, int max, boolean circle, RandomGenerator random) {
        int outer = Math.max(1, max);
        int inner = Math.max(0, Math.min(min, outer - 1));
        int dx;
        int dz;
        if (circle) {
            double angle = random.nextDouble() * Math.PI / 2;
            // Uniform over the ring's area rather than its radius.
            double distance = Math.sqrt(random.nextDouble() * ((double) outer * outer - (double) inner * inner)
                    + (double) inner * inner);
            dx = (int) (Math.cos(angle) * distance);
            dz = (int) (Math.sin(angle) * distance);
        } else {
            do {
                dx = random.nextInt(0, outer + 1);
                dz = random.nextInt(0, outer + 1);
            } while (dx < inner && dz < inner);
        }
        return new int[]{centerX + dx * signX, centerZ + dz * signZ};
    }
}
