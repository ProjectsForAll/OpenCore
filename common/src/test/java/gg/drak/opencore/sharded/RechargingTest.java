package gg.drak.opencore.sharded;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RechargingTest {
    @Test
    void startedBatchesCostAWholeShard() {
        assertEquals(0, Recharging.cost(0, 10));
        assertEquals(1, Recharging.cost(1, 10));
        assertEquals(1, Recharging.cost(10, 10));
        assertEquals(2, Recharging.cost(11, 10));
        assertEquals(10, Recharging.cost(99, 10));
        assertEquals(10, Recharging.cost(100, 10));
        assertEquals(26, Recharging.cost(256, 10));
    }

    @Test
    void extremeSettingsStayInRange() {
        assertEquals(5, Recharging.cost(5, 0));
        assertEquals(1, Recharging.cost(Integer.MAX_VALUE, Integer.MAX_VALUE));
    }
}
