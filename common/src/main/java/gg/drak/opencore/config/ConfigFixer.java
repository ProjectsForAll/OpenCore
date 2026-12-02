package gg.drak.opencore.config;

import gg.drak.opencore.OpenCore;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.experimental.UtilityClass;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Upgrades the data folder's YAML files to the current {@code config-version} before the
 * plugin reads them.
 *
 * <p>Config-version 3 files call gems "play credits" and gem crates {@code PLAY} crates,
 * pay shards for all online time ({@code shards.afk-reward}) and play credits for non-AFK
 * playtime ({@code play-credits.accrual}), and colour scoreboard lines with fixed hex
 * codes. Version 4 pays shards for non-AFK playtime ({@code shards.playtime-reward}) and gems
 * for AFK time ({@code gems.afk-reward}), and colours the scoreboard with
 * {@code %opencore_colors_<name>%}. It reads {@code stats.database} only on lobbies; survival
 * editions keep stats in the main database.
 *
 * <p>Keys, enum values and placeholder tokens are always rewritten. Text an admin can
 * change is only replaced while it still equals the version 3 default, so custom wording
 * survives. Files are edited in place; every top-level key keeps its comments.
 */
@UtilityClass
public class ConfigFixer {
    public static final int VERSION = 4;

    /** The placeholder prefix, as in {@code %opencore_money%}. */
    public static final String PREFIX = "opencore_";
    /** The prefix the plugin used while it was named OpenDonut; still resolved everywhere. */
    public static final String LEGACY_PREFIX = "opendonut_";

    /** Placeholder tokens valid in any file. */
    private static final Map<String, String> TOKENS = ordered(
            "%opencore_play_credits_raw%", "%opencore_gems_raw%",
            "%opencore_play_credits%", "%opencore_gems%",
            "%opencore_play_crate_tokens%", "%opencore_gem_crate_tokens%");

    /** Menu placeholders, only meaningful in {@code guis/}. */
    private static final Map<String, String> MENU_TOKENS = ordered("%play_credits%", "%gems%");

    /** Command syntax inside messages that an admin may have reworded around. */
    private static final Map<String, String> COMMANDS = ordered(
            "/playcredits", "/gems",
            "<vote|play|shard>", "<vote|gem|shard>",
            "<play|shard>", "<gem|shard>",
            "#FFFFFFplay, shard", "#FFFFFFgem, shard");

    /** Version 3 defaults of messages whose wording changed; removed so the new default fills in. */
    private static final Map<String, String> V3_MESSAGES = ordered(
            "play-credits.balance", "#AAAAAAYou have #FFD24A%amount% #AAAAAAplay credits.",
            "play-credits.balance-other", "#FFFFFF%player% #AAAAAAhas #FFD24A%amount% #AAAAAAplay credits.",
            "play-credits.usage", "#FF5555Usage: /playcredits (<target> (get|<add|set|remove> <amount>))",
            "play-credits.invalid-amount", "#FF5555Invalid amount.",
            "play-credits.admin-success", "#00FC88Updated #FFFFFF%player%#00FC88's play credits. New balance: #FFD24A%amount%",
            "play-credits.admin-failed", "#FF5555Could not update #FFFFFF%player%#FF5555's play credits.",
            "play-credits.earned", "#AAAAAAYou earned #FFD24A%amount% play credit(s) #AAAAAAfor playing.",
            "shards.afk-earned", "#AAAAAAYou earned &d%amount% shards #AAAAAAfor being AFK.",
            "crates.usage-set", "#FF5555Usage: /setcrate <vote|play|shard> <crate-name>",
            "crates.token-usage", "#FF5555Usage: /cratetoken <play|shard> <add|remove|get> (<amount> (player)|<player> (amount))",
            "crates.token-unknown-type", "#FF5555Unknown crate token type #FFFFFF%type%#FF5555. Options: #FFFFFFplay, shard");

    /** The version 3 scoreboard colour of each {@code %opencore_<name>%} value. */
    private static final Map<String, String> V3_COLORS = ordered(
            "money", "#00FF00", "shards", "#A503FC", "kills", "#FF0000", "deaths", "#FC7703",
            "playtime", "#FFE600", "team", "#00A6FF");

    private static final String V3_PLAY_CREDITS_LINE = "#ffbb00⌛ #FFFFFFPlay Credits #ffbb00%opencore_play_credits%";
    private static final String GEMS_LINE = "%opencore_colors_gems%◆ &#FFFFFFGems %opencore_colors_gems%%opencore_gems%";

    /** Version 3 lines of the {@code play:} button in {@code guis/cratesgui.yml}, and their replacements. */
    private static final Map<String, String> V3_GEM_BUTTON = ordered(
            "  material: CLOCK", "  material: DIAMOND",
            "  color: \"#FFD24A\"", "  color: \"&#8FDCFF\"",
            "  name: \"<color>Buy Playtime Crate Token\"", "  name: \"<color>Buy Gem Crate Token\"",
            "    - \"<color>Playtime Crate&7. You can\"", "    - \"<color>Gem Crate&7. You can\"",
            "    - \"<color>Playtime Crate &7Types:\"", "    - \"<color>Gem Crate &7Types:\"",
            "    - \"&7Cost: <color>%price% <color>Play Credits\"", "    - \"&7Cost: <color>%price% <color>Gems\"",
            "    - \"&7You have: <color>%amount% <color>Play Credits\"", "    - \"&7You have: <color>%amount% <color>Gems\"");

    /** Version 3 default lines elsewhere in the menu and crate files, and their replacements. */
    private static final Map<String, String> V3_LINES = ordered(
            "    - \"&7Play Credits: <color>%gems%\"", "    - \"&7Gems: <color>%gems%\"",
            "# play / shard: %price% (cost of one token), %amount% (the player's play credits / shards), %tokens% (tokens owned)",
            "# gem / shard: %price% (cost of one token), %amount% (the player's gems / shards), %tokens% (tokens owned)",
            "#  Crates. Place one with /setcrate <vote|play|shard> <crate-name>, remove with /delcrate.",
            "#  Crates. Place one with /setcrate <vote|gem|shard> <crate-name>, remove with /delcrate.",
            "# VOTE -> vote credits, PLAY -> playtime crate tokens, SHARD -> sharded crate tokens.",
            "# VOTE -> vote credits, GEM -> gem crate tokens, SHARD -> sharded crate tokens.",
            "    currency: \"Playtime Crate Tokens\"", "    currency: \"Gem Crate Tokens\"",
            "# What one token costs in /crates: PLAY tokens in play credits, SHARD tokens in shards.",
            "# What one token costs in /crates: GEM tokens in gems, SHARD tokens in shards.",
            "#   type                  VOTE, PLAY or SHARD", "#   type                  VOTE, GEM or SHARD");

    private static final Pattern PLAY_TYPE_KEY = Pattern.compile("^(\\s+)PLAY:(\\s*(?:#.*)?)$");
    private static final Pattern PLAY_TYPE_VALUE = Pattern.compile("^(\\s*type:\\s*)([\"']?)play\\2(\\s*(?:#.*)?)$", Pattern.CASE_INSENSITIVE);

    /** Brings the plugin's data folder up to {@link #VERSION}; a fresh install has nothing to fix. */
    public static void fix() {
        OpenCore plugin = OpenCore.getInstance();
        try {
            int renamed = renamePlaceholderPrefix(plugin.getDataFolder().toPath());
            if (renamed > 0) {
                plugin.logInfo("Renamed %" + LEGACY_PREFIX + "...% placeholders to %" + PREFIX + "...% in " + renamed + " config file(s).");
            }
        } catch (IOException exception) {
            plugin.logSevere("Could not rename the %" + LEGACY_PREFIX + "...% placeholders in the config files; "
                    + "they still resolve through the old prefix.", exception);
        }
        try {
            replaceOldReloadMessage(plugin.getDataFolder().toPath());
        } catch (IOException exception) {
            plugin.logSevere("Could not update general.reload-success in messages.yml.", exception);
        }
        try {
            int from = upgrade(plugin.getDataFolder(), plugin::getResource);
            if (from > 0) {
                plugin.logWarning("Upgraded the OpenCore config files from config-version " + from + " to " + VERSION
                        + ": play credits are now gems, PLAY crates are GEM crates, shards are earned for playtime"
                        + " and gems for AFK time.");
            }
        } catch (IOException exception) {
            plugin.logSevere("Could not upgrade the OpenCore config files to config-version " + VERSION
                    + "; they will be read as they are.", exception);
        }
    }

    /**
     * Upgrades the files in {@code dataFolder}, reading the edition's bundled copies through
     * {@code resources}.
     *
     * @return the config-version upgraded from, or 0 when nothing needed upgrading
     */
    static int upgrade(File dataFolder, Function<String, InputStream> resources) throws IOException {
        File config = new File(dataFolder, "config.yml");
        if (!config.isFile()) {
            return 0;
        }
        int version = YamlConfiguration.loadConfiguration(config).getInt("config-version", 0);
        if (version >= VERSION || version < 3) {
            return 0;
        }
        renamePlaceholderPrefix(dataFolder.toPath());
        replaceTokens(dataFolder.toPath());
        fixConfig(config, bundled(resources, "config.yml"));
        fixMessages(new File(dataFolder, "messages.yml"));
        fixLines(new File(dataFolder, "crates.yml"), false);
        fixLines(new File(dataFolder, "guis/cratesgui.yml"), true);
        fixLines(new File(dataFolder, "guis/healplategui.yml"), false);
        return version;
    }

    /**
     * Rewrites {@code %opendonut_<name>%} to {@code %opencore_<name>%} in every config file,
     * whatever its config-version.
     *
     * @return how many files changed
     */
    static int renamePlaceholderPrefix(Path dataFolder) throws IOException {
        int changed = 0;
        for (Path file : userYamlFiles(dataFolder)) {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            String fixed = text.replace("%" + LEGACY_PREFIX, "%" + PREFIX);
            if (!fixed.equals(text)) {
                Files.writeString(file, fixed, StandardCharsets.UTF_8);
                changed++;
            }
        }
        return changed;
    }

    /** The {@code general.reload-success} text from before it showed the reload time. */
    private static final String OLD_RELOAD_MESSAGE = "&fConfiguration reloaded.";
    private static final String RELOAD_MESSAGE = "&#00FC88OpenCore configs reloaded! &#AAAAAA(&#FFFFFF%ms%ms&#AAAAAA)";

    /**
     * Swaps {@code general.reload-success} for the timed message while it still holds the
     * old default, whatever the config-version. Reworded messages are left alone. The file
     * is edited as text so its comments survive.
     */
    static void replaceOldReloadMessage(Path dataFolder) throws IOException {
        Path file = dataFolder.resolve("messages.yml");
        if (!Files.isRegularFile(file)) {
            return;
        }
        String text = Files.readString(file, StandardCharsets.UTF_8);
        String fixed = text
                .replace("reload-success: \"" + OLD_RELOAD_MESSAGE + "\"", "reload-success: \"" + RELOAD_MESSAGE + "\"")
                .replace("reload-success: '" + OLD_RELOAD_MESSAGE + "'", "reload-success: '" + RELOAD_MESSAGE + "'");
        if (!fixed.equals(text)) {
            Files.writeString(file, fixed, StandardCharsets.UTF_8);
        }
    }

    /** Placeholder tokens in every YAML file outside the legacy and data folders. */
    private static void replaceTokens(Path dataFolder) throws IOException {
        for (Path file : userYamlFiles(dataFolder)) {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            String fixed = replaceAll(text, TOKENS);
            if (dataFolder.relativize(file).getName(0).toString().equals("guis")) {
                fixed = replaceAll(fixed, MENU_TOKENS);
            }
            if (!fixed.equals(text)) {
                Files.writeString(file, fixed, StandardCharsets.UTF_8);
            }
        }
    }

    /** Every YAML file in the data folder outside the legacy and data folders. */
    private static List<Path> userYamlFiles(Path dataFolder) throws IOException {
        if (!Files.isDirectory(dataFolder)) {
            return List.of();
        }
        try (Stream<Path> walk = Files.walk(dataFolder)) {
            return walk.filter(path -> path.toString().endsWith(".yml") && Files.isRegularFile(path))
                    .filter(path -> {
                        String top = dataFolder.relativize(path).getName(0).toString();
                        return !top.startsWith("legacy-v2") && !top.equals("data");
                    })
                    .toList();
        }
    }

    private static void fixConfig(File file, YamlConfiguration defaults) throws IOException {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);

        move(yaml, "features.play-credits-enabled", "features.gems-enabled");
        // Gems keep the play credits' balances, so they keep their starting balance.
        move(yaml, "play-credits.starting", "gems.starting-balance");
        // The old shard reward counted AFK time (optionally all online time); it now pays gems.
        move(yaml, "shards.afk-reward.enabled", "gems.afk-reward.enabled");
        move(yaml, "shards.afk-reward.interval-seconds", "gems.afk-reward.interval-seconds");
        move(yaml, "shards.afk-reward.amount", "gems.afk-reward.amount");
        yaml.set("shards.afk-reward", null);
        // The old play credit accrual counted non-AFK playtime; it now pays shards.
        move(yaml, "play-credits.accrual.amount", "shards.playtime-reward.amount");
        if (yaml.contains("play-credits.accrual.x-millis")) {
            long millis = yaml.getLong("play-credits.accrual.x-millis", 600_000L);
            yaml.set("shards.playtime-reward.interval-seconds", Math.max(1L, millis / 1000L));
        }
        yaml.set("play-credits", null);
        // An enabled one is left for the stats module to warn about, so its settings are not lost.
        if (defaults != null && !defaults.contains("stats.database") && !yaml.getBoolean("stats.database.enabled", false)) {
            yaml.set("stats.database", null);
        }

        List<String> lines = yaml.getStringList("scoreboard.lines");
        if (!lines.isEmpty()) {
            yaml.set("scoreboard.lines", lines.stream().map(ConfigFixer::scoreboardLine).toList());
        }

        if (defaults != null) {
            if (defaults.contains("features.gems-enabled")) {
                adoptComments(yaml, defaults, "features.gems-enabled");
            }
            for (String section : List.of("gems", "shards.playtime-reward", "colors")) {
                fillFrom(yaml, defaults, section);
            }
        }
        yaml.set("config-version", VERSION);
        yaml.save(file);
    }

    /** A version 3 scoreboard line with its default colours swapped for {@code %opencore_colors_<name>%}. */
    private static String scoreboardLine(String line) {
        if (line.equals(V3_PLAY_CREDITS_LINE) || line.equals(V3_PLAY_CREDITS_LINE.replace("play_credits", "gems"))) {
            return GEMS_LINE;
        }
        for (Map.Entry<String, String> entry : V3_COLORS.entrySet()) {
            String token = "%opencore_" + entry.getKey() + "%";
            String hex = entry.getValue();
            String value = hex + token;
            int at = line.toUpperCase(Locale.ROOT).indexOf(value.toUpperCase(Locale.ROOT));
            if (at < 0 || !line.regionMatches(true, 0, hex, 0, hex.length())) {
                continue;
            }
            String color = "%opencore_colors_" + entry.getKey() + "%";
            return color + line.substring(hex.length(), at) + color + token + line.substring(at + value.length());
        }
        return line;
    }

    private static void fixMessages(File file) throws IOException {
        if (!file.isFile()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (Map.Entry<String, String> entry : V3_MESSAGES.entrySet()) {
            String path = entry.getKey();
            if (!yaml.isString(path)) {
                continue;
            }
            String value = yaml.getString(path);
            if (entry.getValue().equals(value)) {
                yaml.set(path, null);
            } else if (path.startsWith("play-credits.")) {
                String target = "gems." + path.substring("play-credits.".length());
                if (!yaml.contains(target)) {
                    yaml.set(target, replaceAll(value, COMMANDS));
                }
                yaml.set(path, null);
            } else {
                yaml.set(path, replaceAll(value, COMMANDS));
            }
        }
        ConfigurationSection old = yaml.getConfigurationSection("play-credits");
        if (old != null) {
            for (String key : old.getKeys(true)) {
                if (!old.isConfigurationSection(key) && !yaml.contains("gems." + key)) {
                    yaml.set("gems." + key, old.get(key));
                }
            }
            yaml.set("play-credits", null);
        }
        yaml.save(file);
    }

    /**
     * Line edits for the crate and menu files, which are not merged with their defaults:
     * {@code PLAY} crate type keys and values become {@code GEM}, and version 3 default lines
     * become their version 4 text. With {@code gemButton}, the top-level {@code play:}
     * button becomes {@code gem:}.
     */
    private static void fixLines(File file, boolean gemButton) throws IOException {
        if (!file.isFile()) {
            return;
        }
        String text = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        String newline = text.contains("\r\n") ? "\r\n" : "\n";
        List<String> out = new ArrayList<>();
        boolean inButton = false;
        boolean hasGem = gemButton && Pattern.compile("(?m)^gem:").matcher(text).find();
        for (String line : text.split("\\r?\n", -1)) {
            if (gemButton && !line.isEmpty() && !Character.isWhitespace(line.charAt(0)) && !line.startsWith("#")) {
                inButton = !hasGem && line.startsWith("play:");
                if (inButton) {
                    line = "gem:" + line.substring("play:".length());
                }
            } else if (inButton) {
                line = V3_GEM_BUTTON.getOrDefault(line, line);
            }
            line = V3_LINES.getOrDefault(line, line);
            Matcher key = PLAY_TYPE_KEY.matcher(line);
            if (key.matches()) {
                line = key.group(1) + "GEM:" + key.group(2);
            }
            Matcher value = PLAY_TYPE_VALUE.matcher(line);
            if (value.matches()) {
                line = value.group(1) + value.group(2) + "GEM" + value.group(2) + value.group(3);
            }
            out.add(line);
        }
        String fixed = String.join(newline, out);
        if (!fixed.equals(text)) {
            Files.writeString(file.toPath(), fixed, StandardCharsets.UTF_8);
        }
    }

    private static void move(YamlConfiguration yaml, String from, String to) {
        if (yaml.contains(from) && !yaml.isConfigurationSection(from)) {
            if (!yaml.contains(to)) {
                yaml.set(to, yaml.get(from));
            }
            yaml.set(from, null);
        }
    }

    /** Adds the bundled keys under {@code section} that the file lacks, with their comments. */
    private static void fillFrom(YamlConfiguration yaml, YamlConfiguration defaults, String section) {
        ConfigurationSection bundled = defaults.getConfigurationSection(section);
        if (bundled == null) {
            return;
        }
        adoptComments(yaml, defaults, section);
        for (String key : bundled.getKeys(true)) {
            String path = section + "." + key;
            if (!bundled.isConfigurationSection(key) && !yaml.contains(path)) {
                yaml.set(path, bundled.get(key));
            }
            adoptComments(yaml, defaults, path);
        }
    }

    private static void adoptComments(YamlConfiguration yaml, YamlConfiguration defaults, String path) {
        if (!yaml.contains(path)) {
            return;
        }
        if (yaml.getComments(path).isEmpty()) {
            yaml.setComments(path, defaults.getComments(path));
        }
        if (yaml.getInlineComments(path).isEmpty()) {
            yaml.setInlineComments(path, defaults.getInlineComments(path));
        }
    }

    private static YamlConfiguration bundled(Function<String, InputStream> resources, String resource) {
        try (InputStream in = resources.apply(resource)) {
            return in == null ? null : YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException exception) {
            return null;
        }
    }

    private static String replaceAll(String text, Map<String, String> replacements) {
        String out = text;
        for (Map.Entry<String, String> entry : replacements.entrySet()) {
            out = out.replace(entry.getKey(), entry.getValue());
        }
        return out;
    }

    private static Map<String, String> ordered(String... pairs) {
        Map<String, String> map = new LinkedHashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            map.put(pairs[i], pairs[i + 1]);
        }
        return map;
    }
}
