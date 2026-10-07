package gg.drak.opendonut.time;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TimeSpecTest {
    @Test
    void namedTimes() {
        assertEquals(6_000L, TimeSpec.target("noon").getAsLong());
        assertEquals(18_000L, TimeSpec.target("MIDNIGHT").getAsLong());
        assertEquals(0L, TimeSpec.target("morning").getAsLong());
    }

    @Test
    void clockTimes() {
        assertEquals(6_000L, TimeSpec.target("12PM").getAsLong());
        assertEquals(18_000L, TimeSpec.target("12am").getAsLong());
        assertEquals(19_000L, TimeSpec.target("1am").getAsLong());
        assertEquals(7_000L, TimeSpec.target("1pm").getAsLong());
        assertEquals(9_500L, TimeSpec.target("3:30PM").getAsLong());
        assertEquals(9_500L, TimeSpec.target("15:30").getAsLong());
        assertEquals(0L, TimeSpec.target("6am").getAsLong());
        assertFalse(TimeSpec.target("13pm").isPresent());
        assertFalse(TimeSpec.target("3:75pm").isPresent());
    }

    @Test
    void amountsAreCaseSensitive() {
        assertEquals(500L, TimeSpec.amount("500t").getAsLong());
        assertEquals(48_000L, TimeSpec.amount("2d").getAsLong());
        assertEquals(20L, TimeSpec.amount("1s").getAsLong());
        assertEquals(1_200L, TimeSpec.amount("1m").getAsLong());
        assertEquals(72_000L, TimeSpec.amount("1h").getAsLong());
        assertEquals(1_000L, TimeSpec.amount("1H").getAsLong());
        assertEquals(500L, TimeSpec.amount("30M").getAsLong());
        assertEquals(1L, TimeSpec.amount("4S").getAsLong());
        assertEquals(500L, TimeSpec.amount("0.5H").getAsLong());
        assertFalse(TimeSpec.amount("5x").isPresent());
        assertTrue(TimeSpec.target("1d").isPresent());
    }

    @Test
    void nextOccurrenceMovesForward() {
        assertEquals(30_000L, TimeSpec.next(25_000L, 6_000L));
        assertEquals(54_000L, TimeSpec.next(31_000L, 6_000L));
        assertEquals(30_000L, TimeSpec.next(30_000L, 6_000L));
    }

    @Test
    void clockReadsTicks() {
        assertEquals(new TimeSpec.Clock(6, 0, 0), TimeSpec.Clock.of(0));
        assertEquals(new TimeSpec.Clock(12, 0, 0), TimeSpec.Clock.of(6_000));
        assertEquals(new TimeSpec.Clock(0, 0, 0), TimeSpec.Clock.of(18_000));
        assertEquals(new TimeSpec.Clock(13, 30, 0), TimeSpec.Clock.of(31_500));
        assertEquals(12, TimeSpec.Clock.of(18_000).hour12());
        assertTrue(TimeSpec.Clock.of(18_000).am());
        assertFalse(TimeSpec.Clock.of(6_000).am());
    }
}
