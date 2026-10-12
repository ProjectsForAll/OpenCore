package gg.drak.opendonut.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.stream.Stream;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * {@link ConfigFixer} on the config-version 3 files the essentials edition shipped
 * ({@code src/test/resources/config-v3}), with a few admin edits on top.
 */
class ConfigFixerTest {
    private static final Path FIXTURE = Path.of("src", "test", "resources", "config-v3");
    private static final Path BUNDLED = Path.of("..", "essentials", "src", "main", "resources");

    @TempDir
    Path folder;

    @BeforeEach
    void copyFixture() throws IOException {
        try (Stream<Path> walk = Files.walk(FIXTURE)) {
            for (Path source : walk.toList()) {
                Path target = folder.resolve(FIXTURE.relativize(source).toString());
                if (Files.isDirectory(source)) {
                    Files.createDirectories(target);
                } else {
                    Files.copy(source, target);
                }
            }
        }
        edit("config.yml", "    x-millis: 600000", "    x-millis: 300000");
        edit("messages.yml", "  balance: \"#AAAAAAYou have #FFD24A%amount% #AAAAAAplay credits.\"",
                "  balance: \"&bYour gems: %amount% (/playcredits)\"");
        edit("crates.yml", "  simple:\n    enabled: true\n    hologram: true\n    type: PLAY",
                "  simple:\n    enabled: true\n    hologram: true\n    type: \"play\"");
    }

    @Test
    void upgradesVersion3() throws IOException {
        assertEquals(3, upgrade());
        YamlConfiguration config = load("config.yml");
        assertEquals(ConfigFixer.VERSION, config.getInt("config-version"));
        assertTrue(config.getBoolean("features.gems-enabled"));
        assertFalse(config.contains("features.play-credits-enabled"));
        assertFalse(config.contains("play-credits"));
        assertFalse(config.contains("shards.afk-reward"));
        assertEquals(300, config.getLong("shards.playtime-reward.interval-seconds"));
        assertEquals(1, config.getLong("shards.playtime-reward.amount"));
        assertTrue(config.getBoolean("shards.playtime-reward.enabled"));
        assertEquals(600, config.getLong("gems.afk-reward.interval-seconds"));
        assertEquals(0, config.getLong("gems.starting-balance"));
        assertEquals("#8FDCFF", config.getString("colors.gems"));
        assertFalse(config.contains("stats.database"));
        assertEquals(300, config.getInt("stats.save-interval-seconds"));
        List<String> lines = config.getStringList("scoreboard.lines");
        assertTrue(lines.contains("%opendonut_colors_money%&l$ #FFFFFFMoney %opendonut_colors_money%%opendonut_money%"), lines.toString());
        assertTrue(lines.contains("%opendonut_colors_gems%◆ #FFFFFFGems %opendonut_colors_gems%%opendonut_gems%"), lines.toString());
        assertTrue(lines.contains("%opendonut_colors_team%🪓 #FFFFFFTeam %opendonut_colors_team%%opendonut_team%"), lines.toString());
        assertTrue(lines.contains("#AAAAAA%opendonut_region% #AAAAAA(#00A6FF%opendonut_ping%ms#AAAAAA)"), lines.toString());
        assertTrue(Files.readString(folder.resolve("config.yml")).contains("# Gems are earned for time spent AFK"));

        YamlConfiguration messages = load("messages.yml");
        assertFalse(messages.contains("play-credits"));
        assertEquals("&bYour gems: %amount% (/gems)", messages.getString("gems.balance"));
        // Defaults are dropped so the merge with the bundled file writes the new wording.
        assertNull(messages.getString("gems.earned"));
        assertNull(messages.getString("shards.afk-earned"));
        assertNull(messages.getString("crates.token-usage"));

        YamlConfiguration crates = load("crates.yml");
        assertEquals("GEM", crates.getString("crates.featured.type"));
        assertEquals("GEM", crates.getString("crates.simple.type"));
        assertEquals("Gem Crate Tokens", crates.getString("types.GEM.currency"));
        assertEquals(50, crates.getInt("tokens.GEM.price"));
        assertFalse(crates.contains("types.PLAY"));
        assertFalse(Files.readString(folder.resolve("crates.yml")).contains("PLAY"));

        YamlConfiguration menu = load("guis/cratesgui.yml");
        assertFalse(menu.contains("play"));
        assertEquals("<color>Buy Gem Crate Token", menu.getString("gem.name"));
        assertEquals("DIAMOND", menu.getString("gem.material"));
        assertTrue(menu.getStringList("info.lore").contains("&7Gems: <color>%gems%"));
        assertTrue(load("guis/healplategui.yml").getStringList("info.lore").contains("&7Gems: <color>%gems%"));
    }

    @Test
    void runsOnce() throws IOException {
        assertEquals(3, upgrade());
        String config = Files.readString(folder.resolve("config.yml"));
        assertEquals(0, upgrade());
        assertEquals(config, Files.readString(folder.resolve("config.yml")));
    }

    @Test
    void currentFilesAreLeftAlone() throws IOException {
        for (String file : List.of("config.yml", "messages.yml")) {
            Files.copy(BUNDLED.resolve(file), folder.resolve(file), StandardCopyOption.REPLACE_EXISTING);
        }
        String config = Files.readString(folder.resolve("config.yml"));
        assertEquals(0, upgrade());
        assertEquals(config, Files.readString(folder.resolve("config.yml")));
    }

    private int upgrade() throws IOException {
        return ConfigFixer.upgrade(folder.toFile(), resource -> {
            try {
                return Files.newInputStream(BUNDLED.resolve(resource));
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        });
    }

    private YamlConfiguration load(String file) {
        return YamlConfiguration.loadConfiguration(folder.resolve(file).toFile());
    }

    private void edit(String file, String from, String to) throws IOException {
        Path path = folder.resolve(file);
        String text = Files.readString(path, StandardCharsets.UTF_8).replace("\r\n", "\n");
        assertTrue(text.contains(from), file + " lacks: " + from);
        Files.writeString(path, text.replace(from, to), StandardCharsets.UTF_8);
    }
}
