package gg.drak.opendonut.config;

import gg.drak.opendonut.OpenDonut;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * {@code database-config.yml}: the connection settings of the main database
 * ({@code database}) and, on a lobby, the survival servers' stats database
 * ({@code stats-database}). Read once on startup.
 *
 * <p>Installs from before this file kept those settings in {@code config.yml} as
 * {@code database} and {@code stats.database}. While {@code database-config.yml} does not
 * exist yet, {@link #extract} copies them over and cuts their blocks (with the comments
 * above them) out of {@code config.yml}, leaving every other line as it was.
 */
public final class DatabaseConfig {
    public static final String FILE = "database-config.yml";
    /** Sections moved out of {@code config.yml}, by their path there and their path here. */
    private static final String[][] MOVED = {{"database", "database"}, {"stats.database", "stats-database"}};

    private final YamlFile file;

    /** Loads the file, first moving the settings out of an older {@code config.yml}. */
    public DatabaseConfig() {
        OpenDonut plugin = OpenDonut.getInstance();
        try {
            if (extract(plugin.getDataFolder(), plugin::getResource)) {
                plugin.logInfo("Moved the database settings from config.yml into " + FILE + ".");
            }
        } catch (IOException exception) {
            plugin.logSevere("Could not move the database settings from config.yml into " + FILE
                    + "; check both files.", exception);
        }
        this.file = new YamlFile(FILE, true);
    }

    /** A section of the file; empty (all defaults) when it is missing. */
    public ConfigurationSection section(String path) {
        ConfigurationSection section = file.getYaml().getConfigurationSection(path);
        return section == null ? file.getYaml().createSection(path) : section;
    }

    /**
     * Sets {@code database.type} in the file on disk, keeping every other line and comment.
     * Takes effect on the next startup, like every setting here.
     */
    public void setMainType(String type) throws IOException {
        writeType(file.getFile(), "database", type);
        file.reload();
    }

    /**
     * Rewrites the value of {@code <section>.type} in a YAML file, keeping the line's
     * trailing comment and every other line; appends the key to the section when it has none.
     *
     * @return whether the section was found
     */
    static boolean writeType(File target, String section, String type) throws IOException {
        String text = Files.readString(target.toPath(), StandardCharsets.UTF_8);
        String newline = text.contains("\r\n") ? "\r\n" : "\n";
        List<String> lines = new ArrayList<>(Arrays.asList(text.split("\r?\n", -1)));
        int at = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (indent(lines.get(i)) == 0 && lines.get(i).trim().startsWith(section + ":")) {
                at = i;
                break;
            }
        }
        if (at < 0) {
            return false;
        }
        int end = blockEnd(lines, at, 0);
        boolean written = false;
        for (int i = at + 1; i < end; i++) {
            String line = lines.get(i);
            if (indent(line) == 2 && line.trim().startsWith("type:")) {
                int comment = line.indexOf(" #");
                String value = "  type: " + type;
                if (comment >= 0) {
                    // Keeps the comment in its column when the new value fits before it.
                    int pad = Math.max(1, comment + 1 - value.length());
                    value = value + " ".repeat(pad) + line.substring(comment + 1);
                }
                lines.set(i, value);
                written = true;
                break;
            }
        }
        if (!written) {
            lines.add(at + 1, "  type: " + type);
        }
        Files.writeString(target.toPath(), String.join(newline, lines), StandardCharsets.UTF_8);
        return true;
    }

    /**
     * Moves {@code database} and {@code stats.database} from {@code config.yml} into a new
     * {@code database-config.yml} seeded from the bundled copy.
     *
     * @return whether anything was moved; false when the file already exists or
     *     {@code config.yml} has neither section
     */
    static boolean extract(File dataFolder, Function<String, InputStream> resources) throws IOException {
        File target = new File(dataFolder, FILE);
        File config = new File(dataFolder, "config.yml");
        if (target.exists() || !config.isFile()) {
            return false;
        }
        YamlConfiguration source = YamlConfiguration.loadConfiguration(config);
        boolean any = false;
        for (String[] moved : MOVED) {
            any |= source.isConfigurationSection(moved[0]);
        }
        if (!any) {
            return false;
        }
        YamlConfiguration out = new YamlConfiguration();
        try (InputStream bundled = resources.apply(FILE)) {
            if (bundled != null) {
                out.load(new InputStreamReader(bundled, StandardCharsets.UTF_8));
            }
        } catch (org.bukkit.configuration.InvalidConfigurationException exception) {
            throw new IOException("The bundled " + FILE + " is not valid YAML", exception);
        }
        for (String[] moved : MOVED) {
            ConfigurationSection section = source.getConfigurationSection(moved[0]);
            if (section == null) {
                continue;
            }
            for (String key : section.getKeys(true)) {
                if (!section.isConfigurationSection(key)) {
                    out.set(moved[1] + "." + key, section.get(key));
                }
            }
        }
        out.save(target);

        String text = Files.readString(config.toPath(), StandardCharsets.UTF_8);
        String newline = text.contains("\r\n") ? "\r\n" : "\n";
        List<String> lines = new ArrayList<>(Arrays.asList(text.split("\r?\n", -1)));
        for (String[] moved : MOVED) {
            cut(lines, moved[0]);
        }
        Files.writeString(config.toPath(), String.join(newline, lines), StandardCharsets.UTF_8);
        return true;
    }

    /**
     * Removes the block of a section ({@code a} or {@code a.b}) from YAML lines: the key
     * line, everything indented under it, and the comment lines directly above it, plus
     * one of the blank lines around it.
     */
    public static void cut(List<String> lines, String path) {
        String[] parts = path.split("\\.");
        int from = 0;
        int end = lines.size();
        int at = -1;
        int indent = -2;
        for (String part : parts) {
            indent += 2;
            at = -1;
            for (int i = from; i < end; i++) {
                String line = lines.get(i);
                if (indent(line) == indent && line.trim().startsWith(part + ":")) {
                    at = i;
                    break;
                }
            }
            if (at < 0) {
                return;
            }
            from = at + 1;
            end = blockEnd(lines, at, indent);
        }
        int start = at;
        while (start > 0 && indent(lines.get(start - 1)) == indent && lines.get(start - 1).trim().startsWith("#")) {
            start--;
        }
        int stop = blockEnd(lines, at, indent);
        if (start > 0 && lines.get(start - 1).isBlank() && stop < lines.size() && lines.get(stop).isBlank()) {
            stop++;
        }
        lines.subList(start, stop).clear();
    }

    /** The index after the last non-blank line nested under the key at {@code at}. */
    private static int blockEnd(List<String> lines, int at, int indent) {
        int last = at;
        for (int i = at + 1; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.isBlank()) {
                continue;
            }
            if (indent(line) <= indent) {
                break;
            }
            last = i;
        }
        return last + 1;
    }

    private static int indent(String line) {
        int count = 0;
        while (count < line.length() && line.charAt(count) == ' ') {
            count++;
        }
        return line.isBlank() ? Integer.MAX_VALUE : count;
    }
}
