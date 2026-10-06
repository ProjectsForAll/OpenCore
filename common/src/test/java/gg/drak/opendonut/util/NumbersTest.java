package gg.drak.opendonut.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class NumbersTest {
    @Test
    void compactFormats() {
        assertEquals("999", Numbers.compact(999));
        assertEquals("1.5K", Numbers.compact(1500));
        assertEquals("999.99K", Numbers.compact(999_999));
        assertEquals("1.23M", Numbers.compact(1_234_567));
        assertEquals("-2K", Numbers.compact(-2000));
    }

    @Test
    void parsesWhatItFormats() {
        assertEquals(1500, Numbers.parse("1.5K"));
        assertEquals(2_000_000, Numbers.parse("$2m"));
        assertEquals(1000, Numbers.parse("1,000"));
        assertTrue(Double.isNaN(Numbers.parse("abc")));
        assertTrue(Double.isNaN(Numbers.parsePositive("-5")));
    }

    @Test
    void durationsRoundTrip() {
        assertEquals(90_061_000L, Durations.parseMillis("1d1h1m1s"));
        assertEquals("1d 1h 1m 1s", Durations.format(90_061_000L));
        assertEquals("0s", Durations.format(10));
        assertEquals(-1L, Durations.tryParseMillis("5x"));
    }
}
