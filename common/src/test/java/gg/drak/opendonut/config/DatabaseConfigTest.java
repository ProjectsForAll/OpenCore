package gg.drak.opendonut.config;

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

/** {@link DatabaseConfig#extract} on a {@code config.yml} that still holds the database settings. */
class DatabaseConfigTest {
    private static final Path LOBBY = Path.of("..", "lobby", "src", "main", "resources");

    @TempDir
    Path folder;

    private static final String CONFIG = String.join("\n",
            "config-version: 4",
            "",
            "# Storage.",
            "# More storage notes.",
            "database:",
            "  type: mysql          # sqlite | mysql",
            "  table-prefix: \"tp_\"",
            "  mysql:",
            "    host: db.example",
            "    password: \"secret\"",
            "",
            "legacy-migration:",
            "  enabled: true",
            "",
            "stats:",
            "  # Kept.",
            "  save-interval-seconds: 300",
            "  # The stats database.",
            "  database:",
            "    enabled: true",
            "    record: false",
            "    mysql:",
            "      host: stats.example",
            "",
            "# Next section.",
            "punishments:",
            "  ban-id-format: \"DS-{id}\"",
            "");

    @Test
    void movesBothSections() throws IOException {
        Files.writeString(folder.resolve("config.yml"), CONFIG, StandardCharsets.UTF_8);
        assertTrue(DatabaseConfig.extract(folder.toFile(), DatabaseConfigTest::lobbyResource));

        YamlConfiguration moved = YamlConfiguration.loadConfiguration(folder.resolve(DatabaseConfig.FILE).toFile());
        assertEquals("mysql", moved.getString("database.type"));
        assertEquals("tp_", moved.getString("database.table-prefix"));
        assertEquals("db.example", moved.getString("database.mysql.host"));
        assertEquals("secret", moved.getString("database.mysql.password"));
        // Keys the old section left out keep the bundled value.
        assertEquals(3306, moved.getInt("database.mysql.port"));
        assertTrue(moved.getBoolean("stats-database.enabled"));
        assertEquals("stats.example", moved.getString("stats-database.mysql.host"));

        String text = Files.readString(folder.resolve("config.yml"), StandardCharsets.UTF_8);
        assertFalse(text.contains("Storage"), text);
        assertFalse(text.contains("The stats database"), text);
        assertFalse(text.contains("host:"), text);
        assertTrue(text.contains("  # Kept.\n  save-interval-seconds: 300\n\n# Next section.\npunishments:"), text);
        assertTrue(text.startsWith("config-version: 4\n\nlegacy-migration:\n  enabled: true\n\nstats:"), text);

        // Runs once: the file now exists.
        assertFalse(DatabaseConfig.extract(folder.toFile(), DatabaseConfigTest::lobbyResource));
    }

    @Test
    void leavesConfigWithoutDatabase() throws IOException {
        Files.writeString(folder.resolve("config.yml"), "config-version: 4\n", StandardCharsets.UTF_8);
        assertFalse(DatabaseConfig.extract(folder.toFile(), DatabaseConfigTest::lobbyResource));
        assertFalse(Files.exists(folder.resolve(DatabaseConfig.FILE)));
    }

    private static InputStream lobbyResource(String name) {
        try {
            return Files.newInputStream(LOBBY.resolve(name));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }
    @Test
    void writesMainTypeKeepingComments() throws IOException {
        Path file = folder.resolve(DatabaseConfig.FILE);
        Files.writeString(file, String.join("\n",
                "# Header.",
                "database:",
                "  type: sqlite          # sqlite | mysql",
                "  table-prefix: \"od_\"",
                "",
                "stats-database:",
                "  type: sqlite",
                ""), StandardCharsets.UTF_8);
        assertTrue(DatabaseConfig.writeType(file.toFile(), "database", "mysql"));

        String text = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(text.contains("  type: mysql           # sqlite | mysql"), text);
        assertTrue(text.contains("# Header."));
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
        assertEquals("mysql", yaml.getString("database.type"));
        assertEquals("sqlite", yaml.getString("stats-database.type"));
        assertEquals("od_", yaml.getString("database.table-prefix"));
    }
}
