package gg.drak.opencore.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link FeaturesConfig#extract} on a {@code config.yml} that still holds flat feature switches. */
class FeaturesConfigMoveTest {
    private static final Path RESOURCES = Path.of("src", "main", "resources");

    @TempDir
    Path folder;

    private static final String CONFIG = String.join("\n",
            "config-version: 4",
            "",
            "# Feature toggles. Every toggle can also be flipped live in /serversettings.",
            "features:",
            "  economy-enabled: false",
            "  rtp-enabled: true",
            "  rtp-nether-enabled: false",
            "  leaderboard-ranks-enabled: false   # comment",
            "  bat-phantom-membrane-drops: true",
            "  hologram-transparent-background-enabled: true",
            "  custom-thing-enabled: false",
            "",
            "# Small command toggles.",
            "commands:",
            "  kill: true",
            "");

    @Test
    void movesFlatSwitchesIntoTree() throws IOException {
        Files.writeString(folder.resolve("config.yml"), CONFIG, StandardCharsets.UTF_8);
        assertTrue(FeaturesConfig.extract(folder.toFile(), FeaturesConfigMoveTest::resource));

        YamlConfiguration moved = YamlConfiguration.loadConfiguration(folder.resolve(FeaturesConfig.FILE).toFile());
        assertFalse(moved.getBoolean("features.economy.enabled"));
        assertTrue(moved.getBoolean("features.rtp.enabled"));
        assertFalse(moved.getBoolean("features.rtp.nether.enabled"));
        assertFalse(moved.getBoolean("features.leaderboards.ranks.enabled"));
        assertTrue(moved.getBoolean("features.bat-phantom-membrane-drops.enabled"));
        assertTrue(moved.getBoolean("features.hologram-transparent-background.enabled"));
        assertFalse(moved.getBoolean("features.custom-thing.enabled"));
        // Switches the old section left out keep the bundled value.
        assertTrue(moved.getBoolean("features.rtp.overworld.enabled"));
        assertFalse(moved.getBoolean("features.enderchest.enabled"));
        assertFalse(moved.contains("features.economy-enabled"));

        String text = Files.readString(folder.resolve("config.yml"), StandardCharsets.UTF_8);
        assertEquals(String.join("\n",
                "config-version: 4",
                "",
                "# Small command toggles.",
                "commands:",
                "  kill: true",
                ""), text);

        // Runs once: the file now exists.
        assertFalse(FeaturesConfig.extract(folder.toFile(), FeaturesConfigMoveTest::resource));
    }

    @Test
    void leavesConfigWithoutFeatures() throws IOException {
        Files.writeString(folder.resolve("config.yml"), "config-version: 4\n", StandardCharsets.UTF_8);
        assertFalse(FeaturesConfig.extract(folder.toFile(), FeaturesConfigMoveTest::resource));
        assertFalse(Files.exists(folder.resolve(FeaturesConfig.FILE)));
    }

    @Test
    void namesFlatKeys() {
        assertEquals("rtp.zone", FeaturesConfig.featureOf("rtp-zone-enabled"));
        assertEquals("leaderboards.ranks", FeaturesConfig.featureOf("leaderboard-ranks-enabled"));
        assertEquals("community-goals", FeaturesConfig.featureOf("community-goals-enabled"));
    }

    private static InputStream resource(String name) {
        try {
            return Files.newInputStream(RESOURCES.resolve(name));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
}
