package gg.drak.opencore.customgui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class CustomGuiTest {
    private final List<String> problems = new ArrayList<>();

    private static YamlConfiguration yaml(String text) throws InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(text);
        return yaml;
    }

    private List<Integer> slots(String text) throws InvalidConfigurationException {
        return List.copyOf(Slots.of(yaml(text), 27, problems));
    }

    @Test
    void readsSingleSlotsListsAndRanges() throws InvalidConfigurationException {
        assertEquals(List.of(13), slots("slot: 13"));
        assertEquals(List.of(3, 4, 5), slots("slot: 3-5"));
        assertEquals(List.of(10, 12, 13, 14), slots("slots: [10, \"12-14\", 13]"));
        assertTrue(problems.isEmpty(), problems.toString());
    }

    @Test
    void reportsBadSlotsAndKeepsTheRest() throws InvalidConfigurationException {
        assertEquals(List.of(1), slots("slots: [1, 27, x, \"5-2\", -1]"));
        assertEquals(4, problems.size(), problems.toString());
        problems.clear();
        assertTrue(slots("name: x").isEmpty());
        assertEquals(1, problems.size());
    }

    @Test
    void readsCommandsAndPermission() throws InvalidConfigurationException {
        CustomGui gui = CustomGui.read("shop", yaml("rows: 9\ncommands: [/Shop, store]\npermission: default"), problems);
        assertEquals(6, gui.rows());
        assertEquals(List.of("shop", "store"), gui.commands());
        assertEquals("opencore.custom-guis.shop", gui.permission());
        assertEquals(2, problems.size(), problems.toString());
        assertEquals(List.of("menu"), CustomGui.read("x", yaml("commands: menu"), problems).commands());
    }

    @Test
    void bundledExampleHasNoProblems() {
        CustomGui gui = CustomGui.read("example", YamlConfiguration.loadConfiguration(new InputStreamReader(
                CustomGuiTest.class.getResourceAsStream("/custom-guis/example.yml"), StandardCharsets.UTF_8)), problems);
        assertTrue(problems.isEmpty(), problems.toString());
        assertFalse(gui.buttons().isEmpty());
        assertTrue(gui.commands().isEmpty());
    }
}