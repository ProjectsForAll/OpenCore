package gg.drak.opendonut.placeholders;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.teams.Team;
import gg.drak.opendonut.util.Durations;
import gg.drak.opendonut.util.Numbers;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;

/**
 * Formatted per-player values shared by the scoreboard, chat hover, menus and the
 * {@code %opendonut_<value>%} placeholders (which work with or without PlaceholderAPI).
 */
public final class PlayerValues {
    private static final Pattern TOKEN = Pattern.compile("%opendonut_([a-z0-9_]+)%");

    private final DonutSMPCore plugin;

    public PlayerValues(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    /** Replaces every {@code %opendonut_<value>%} token OpenDonut knows in {@code text}. */
    public String apply(OfflinePlayer player, String text) {
        if (text == null || !text.contains("%opendonut_")) {
            return text;
        }
        Matcher matcher = TOKEN.matcher(text);
        StringBuilder out = new StringBuilder(text.length());
        while (matcher.find()) {
            String value = resolve(player, matcher.group(1));
            matcher.appendReplacement(out, Matcher.quoteReplacement(value == null ? matcher.group() : value));
        }
        return matcher.appendTail(out).toString();
    }

    /** The value for a placeholder name (the part after {@code opendonut_}), or null if unknown. */
    public String resolve(OfflinePlayer player, String name) {
        String key = name.toLowerCase(Locale.ROOT);
        Player online = player == null ? null : player.getPlayer();
        return switch (key) {
            case "money" -> money(player);
            case "money_raw" -> player == null ? "0" : raw(plugin.economy().balance(player));
            case "shards" -> shards(player);
            case "shards_raw" -> player == null ? "0" : String.valueOf(plugin.shards().balance(player.getUniqueId()));
            case "credits" -> player == null ? "0" : plugin.credits().format(plugin.credits().balance(player.getUniqueId()));
            case "credits_raw" -> player == null ? "0" : String.valueOf(plugin.credits().balance(player.getUniqueId()));
            case "kills" -> kills(player);
            case "deaths" -> deaths(player);
            case "mob_kills" -> player == null ? "0" : Numbers.grouped(stat(player, Statistic.MOB_KILLS));
            case "playtime" -> playtime(player);
            case "team", "team_name" -> team(player);
            case "ping" -> online == null ? "0" : String.valueOf(online.getPing());
            case "region" -> plugin.conf().string("region-name", "NA East");
            case "user_displayname", "displayname" -> online == null ? name(player) : plugin.display().displayNameRaw(online);
            case "user_nickname", "nickname" -> online == null ? name(player) : plugin.display().nickname(online);
            case "tag" -> online == null ? "" : plugin.tags().activeDisplay(online);
            case "tag_left" -> padded(online, true);
            case "tag_right" -> padded(online, false);
            case "afk" -> online != null && plugin.afk() != null && plugin.afk().isAfk(online)
                    ? plugin.messages().raw("afk.placeholder") : "";
            case "combat" -> online != null && plugin.combat() != null && plugin.combat().isTagged(online) ? "true" : "false";
            case "combat_seconds" -> online == null || plugin.combat() == null ? "0"
                    : String.valueOf(plugin.combat().secondsLeft(online));
            case "homes" -> player == null ? "0" : String.valueOf(plugin.homes().homes(player.getUniqueId()).size());
            case "homes_max" -> online == null ? "0" : limit(plugin.homes().limit(online));
            case "blocks_broken" -> player == null || plugin.stats() == null ? "0"
                    : Numbers.grouped(plugin.stats().counter(player.getUniqueId(), "blocks_broken"));
            case "blocks_placed" -> player == null || plugin.stats() == null ? "0"
                    : Numbers.grouped(plugin.stats().counter(player.getUniqueId(), "blocks_placed"));
            default -> null;
        };
    }

    public String money(OfflinePlayer player) {
        if (player == null || !plugin.economy().available()) {
            return "0";
        }
        return Numbers.compact(plugin.economy().balance(player));
    }

    public String shards(OfflinePlayer player) {
        return player == null ? "0" : plugin.shards().format(plugin.shards().balance(player.getUniqueId()));
    }

    public String kills(OfflinePlayer player) {
        return player == null ? "0" : Numbers.grouped(stat(player, Statistic.PLAYER_KILLS));
    }

    public String deaths(OfflinePlayer player) {
        return player == null ? "0" : Numbers.grouped(stat(player, Statistic.DEATHS));
    }

    public String playtime(OfflinePlayer player) {
        return player == null ? "0s" : Durations.formatShort(stat(player, Statistic.PLAY_ONE_MINUTE) * 50L);
    }

    public String team(OfflinePlayer player) {
        Team team = player == null || plugin.teams() == null ? null : plugin.teams().teamOf(player.getUniqueId());
        return team == null ? plugin.messages().raw("teams.no-team-placeholder") : team.getRawDisplayName();
    }

    /** A vanilla statistic; offline players are read from their stats file. */
    public static long stat(OfflinePlayer player, Statistic statistic) {
        try {
            return player.getStatistic(statistic);
        } catch (RuntimeException exception) {
            return 0L;
        }
    }

    private String padded(Player player, boolean left) {
        String tag = player == null ? "" : plugin.tags().activeDisplay(player);
        if (tag.isEmpty()) {
            return "";
        }
        return left ? " " + tag : tag + " ";
    }

    private static String name(OfflinePlayer player) {
        return player == null || player.getName() == null ? "" : player.getName();
    }

    private static String limit(int value) {
        return value == Integer.MAX_VALUE ? "∞" : String.valueOf(value);
    }

    private static String raw(double value) {
        return value == Math.floor(value) ? String.valueOf((long) value) : String.valueOf(value);
    }
}
