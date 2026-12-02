package gg.drak.opencore.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Long spans such as credit-shop rank time limits, where {@code m} means months. */
class DurationsTest {
    private static final long DAY = 86_400_000L;

    @Test
    void monthIsThirtyDays() {
        assertEquals(30 * DAY, Durations.parseLongMillis("1m"));
        assertEquals(30 * DAY, Durations.parseLongMillis("1mo"));
        assertEquals(60 * DAY + 2 * DAY, Durations.parseLongMillis("2m 2d"));
    }

    @Test
    void otherUnits() {
        assertEquals(15 * 60_000L, Durations.parseLongMillis("15min"));
        assertEquals(14 * DAY, Durations.parseLongMillis("2w"));
        assertEquals(365 * DAY, Durations.parseLongMillis("1Y"));
    }

    @Test
    void noLimit() {
        assertEquals(0L, Durations.parseLongMillis("none"));
        assertEquals(0L, Durations.parseLongMillis("permanent"));
        assertEquals(0L, Durations.parseLongMillis("0"));
        assertEquals(0L, Durations.parseLongMillis(""));
    }

    @Test
    void invalid() {
        assertEquals(-1L, Durations.tryParseLongMillis("5"));
        assertEquals(-1L, Durations.tryParseLongMillis("3x"));
        assertEquals(-1L, Durations.tryParseLongMillis("m"));
        assertEquals(-1L, Durations.tryParseLongMillis("0d"));
    }

    @Test
    void formatsBack() {
        assertEquals("1mo", Durations.formatLong(30 * DAY));
        assertEquals("1y 1mo 2d", Durations.formatLong(365 * DAY + 32 * DAY));
        assertEquals("2h 30min", Durations.formatLong(150 * 60_000L));
    }
}
