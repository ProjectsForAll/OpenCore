package gg.drak.opendonut.collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link CollectionsConfig#extract} on a {@code config.yml} that still holds the collections settings. */
class CollectionsConfigMoveTest {
    private static final Path RESOURCES = Path.of("src", "main", "resources");

    @TempDir
    Path folder;

    private static final String CONFIG = String.join("\n",
            "config-version: 4",
            "",
            "features:",
            "  collections-enabled: true",
            "",
            "# Collections: blocks broken.",
            "collections:",
            "  track-fishing: false",
            "  tier-rewards:",
            "    remind-interval-minutes: 10",
            "  daily:",
            "    pool:",
            "      cobble: {amount: 100, name: \"Mine %amount% Cobblestone\"}",
            "  shop:",
            "    items:",
            "      coast-trim: {material: COAST_ARMOR_TRIM_SMITHING_TEMPLATE, price: 250}",
            "      ward-trim: {material: WARD_ARMOR_TRIM_SMITHING_TEMPLATE, price: 750}",
            "      silence-trim: {material: SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE, price: 1000}",
            "",
            "# Slayer.",
            "slayer:",
            "  count-spawner-mobs: true",
            "");

    @Test
    void movesSectionAndRaisesDefaultTrimPrices() throws IOException {
        Files.writeString(folder.resolve("config.yml"), CONFIG, StandardCharsets.UTF_8);
        assertTrue(CollectionsConfig.extract(folder.toFile(), CollectionsConfigMoveTest::resource));

        YamlConfiguration moved = YamlConfiguration.loadConfiguration(folder.resolve(CollectionsConfig.FILE).toFile());
        assertFalse(moved.getBoolean("track-fishing"));
        assertEquals(10, moved.getInt("tier-rewards.remind-interval-minutes"));
        // Keys the old section left out keep the bundled value.
        assertTrue(moved.getBoolean("track-block-break"));
        assertEquals(5, moved.getLong("shop.points-per-money"));
        // Pools and item lists are taken whole, so removed entries stay removed.
        assertEquals(List.of("cobble"), List.copyOf(moved.getConfigurationSection("daily.pool").getKeys(false)));
        assertEquals(100, moved.getLong("daily.pool.cobble.amount"));
        assertEquals(List.of("coast-trim", "ward-trim", "silence-trim"),
                List.copyOf(moved.getConfigurationSection("shop.items").getKeys(false)));
        assertNull(moved.get("shop.items.sniffer-egg"));
        // Old default trim prices double; a custom price stays.
        assertEquals(500, moved.getLong("shop.items.coast-trim.price"));
        assertEquals(750, moved.getLong("shop.items.ward-trim.price"));
        assertEquals(2000, moved.getLong("shop.items.silence-trim.price"));

        String text = Files.readString(folder.resolve("config.yml"), StandardCharsets.UTF_8);
        assertFalse(text.contains("Collections: blocks broken"), text);
        assertFalse(text.contains("track-fishing"), text);
        assertTrue(text.contains("  collections-enabled: true\n\n# Slayer.\nslayer:"), text);

        // Runs once: the file now exists.
        assertFalse(CollectionsConfig.extract(folder.toFile(), CollectionsConfigMoveTest::resource));
    }

    @Test
    void leavesConfigWithoutCollections() throws IOException {
        Files.writeString(folder.resolve("config.yml"), "config-version: 4\n", StandardCharsets.UTF_8);
        assertFalse(CollectionsConfig.extract(folder.toFile(), CollectionsConfigMoveTest::resource));
        assertFalse(Files.exists(folder.resolve(CollectionsConfig.FILE)));
    }

    private static InputStream resource(String name) {
        try {
            return Files.newInputStream(RESOURCES.resolve(name));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
