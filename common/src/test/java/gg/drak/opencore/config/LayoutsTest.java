package gg.drak.opencore.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

/** {@link Layouts} against a server's RTP layout that has no {@code last-location} section. */
class LayoutsTest {
    private static YamlConfiguration layout() {
        YamlConfiguration layout = new YamlConfiguration();
        layout.set("buttons.overworld.name", "Custom");
        layout.set("buttons.nether.name", "");
        layout.setDefaults(YamlConfiguration.loadConfiguration(new InputStreamReader(
                LayoutsTest.class.getResourceAsStream("/guis/donutrtpgui.yml"), StandardCharsets.UTF_8)));
        return layout;
    }

    @Test
    void missingSectionReadsTheBundledName() {
        ConfigurationSection button = layout().getConfigurationSection("last-location.buttons.return");
        assertEquals("", button.getString("name", ""));
        assertEquals("&#1FFD98Return to Last Location?", Layouts.text(button, "name", ""));
        assertEquals(11, Layouts.number(button, "slot", 0));
    }

    @Test
    void serverValuesWinEvenWhenEmpty() {
        assertEquals("Custom", Layouts.text(layout(), "buttons.overworld.name", ""));
        assertEquals("", Layouts.text(layout(), "buttons.nether.name", "x"));
    }

    @Test
    void fallbackIsUsedWhenNeitherFileHasTheKey() {
        ConfigurationSection button = layout().getConfigurationSection("last-location.buttons.return");
        assertEquals("x", Layouts.text(button, "missing", "x"));
        assertEquals(1, Layouts.number(button, "amount", 1));
        assertTrue(Layouts.flag(button, "missing", true));
        assertFalse(Layouts.flag(button, "glow", false));
    }
}
