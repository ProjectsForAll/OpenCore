package gg.drak.opendonut.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TextTest {
    @Test
    void bareHexBecomesAmpersandHex() {
        assertEquals("&#FF0000Hi", Text.normalize("#FF0000Hi"));
    }

    @Test
    void spacedHexCollapses() {
        assertEquals("&#A1B2C3x", Text.normalize("§x§A§1§B§2§C§3x"));
    }

    @Test
    void miniMessageHexIsLeftAlone() {
        assertEquals("<#FF0000>a<gradient:#000000:#FFFFFF>b</gradient>",
                Text.normalize("<#FF0000>a<gradient:#000000:#FFFFFF>b</gradient>"));
    }

    @Test
    void legacyAndHexRenderToPlainText() {
        assertEquals("Money 5", Text.strip("#00FF00&lMoney &f5"));
    }

    @Test
    void miniMessageRendersToPlainText() {
        assertEquals("Owner Bob", Text.strip("<gradient:#FF0000:#0000FF>Owner</gradient> &7Bob"));
    }
}
