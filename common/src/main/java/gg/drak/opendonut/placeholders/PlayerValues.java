package gg.drak.opendonut.placeholders;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.stats.StatsModule;
import gg.drak.opendonut.teams.Team;
import gg.drak.opendonut.util.Durations;
import gg.drak.opendonut.util.Numbers;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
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

    private final OpenDonut plugin = OpenDonut.getInstance();
    /** The names {@link #resolve} answers itself, in the order {@code /placeholders} lists them. */
    private static final List<String> NAMES = List.of(
            "money", "money_raw", "shards", "shards_raw", "gems", "gems_raw", "vote_credits", "vote_credits_raw",
            "credits", "credits_raw", "gem_crate_tokens", "shard_crate_tokens", "kills", "deaths", "mob_kills",
            "playtime", "blocks_broken", "blocks_placed", "ffa_kills", "team", "ping", "region", "server_name",
            "server_name_display", "server_discord_link", "displayname", "nickname", "tag", "tag_left", "tag_right",
            "afk", "combat", "combat_seconds", "homes", "homes_max");

    private final List<Resolver> resolvers = new CopyOnWriteArrayList<>();
    private final List<Supplier<? extends Collection<String>>> resolverNames = new CopyOnWriteArrayList<>();

    /** Values a feature outside this class provides; asked, in order, for names this class doesn't know. */
    @FunctionalInterface
    public interface Resolver {
        /** The value for the lower-cased placeholder {@code name}, or null when it isn't this resolver's. */
        String resolve(OfflinePlayer player, String name);
    }

    public void addResolver(Resolver resolver) {
        resolvers.add(resolver);
    }

    /** Like {@link #addResolver(Resolver)}, with the names {@code resolver} answers listed in {@code /placeholders}. */
    public void addResolver(Supplier<? extends Collection<String>> names, Resolver resolver) {
        resolverNames.add(names);
        resolvers.add(resolver);
    }

    /** Every placeholder name OpenDonut can list (the part after {@code opendonut_}). */
    public List<String> names() {
        List<String> names = new ArrayList<>(NAMES);
        var colors = plugin.getConf().yaml().getConfigurationSection("colors");
        if (colors != null) {
            colors.getKeys(false).forEach(key -> names.add("colors_" + key));
        }
        for (Supplier<? extends Collection<String>> supplier : resolverNames) {
            for (String name : supplier.get()) {
                if (!names.contains(name)) {
                    names.add(name);
                }
            }
        }
        return names;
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
        if (key.startsWith("colors_")) {
            return plugin.getConf().yaml().getString("colors." + key.substring("colors_".length()));
        }
        String value = switch (key) {
            case "money" -> money(player);
            case "money_raw" -> player == null ? "0" : plugin.getEconomy() != null ? raw(plugin.getEconomy().balance(player))
                    : raw(mirrored(player, "money"));
            case "shards" -> shards(player);
            case "shards_raw" -> player == null ? "0" : plugin.getShards() != null
                    ? String.valueOf(plugin.getShards().balance(player.getUniqueId())) : raw(mirrored(player, "shards"));
            // play_credits and play_crate_tokens are config-version 3's names, still read by other plugins' configs.
            case "gems", "play_credits" -> player == null || plugin.getGems() == null ? "0" : plugin.getGems().format(plugin.getGems().balance(player.getUniqueId()));
            case "gems_raw", "play_credits_raw" -> player == null || plugin.getGems() == null ? "0" : String.valueOf(plugin.getGems().balance(player.getUniqueId()));
            case "vote_credits" -> player == null || plugin.getVoteCredits() == null ? "0" : plugin.getVoteCredits().format(plugin.getVoteCredits().balance(player.getUniqueId()));
            case "vote_credits_raw" -> player == null || plugin.getVoteCredits() == null ? "0" : String.valueOf(plugin.getVoteCredits().balance(player.getUniqueId()));
            case "gem_crate_tokens", "play_crate_tokens" -> player == null || plugin.getCrates() == null || plugin.getCrates().getGemTokens() == null ? "0"
                    : Numbers.compact(plugin.getCrates().getGemTokens().get(player.getUniqueId()));
            case "shard_crate_tokens" -> player == null || plugin.getCrates() == null || plugin.getCrates().getShardTokens() == null ? "0"
                    : Numbers.compact(plugin.getCrates().getShardTokens().get(player.getUniqueId()));
            case "credits" -> player == null || plugin.getCredits() == null ? "0" : plugin.getCredits().format(plugin.getCredits().balance(player.getUniqueId()));
            case "credits_raw" -> player == null || plugin.getCredits() == null ? "0" : String.valueOf(plugin.getCredits().balance(player.getUniqueId()));
            case "kills" -> kills(player);
            case "deaths" -> deaths(player);
            case "mob_kills" -> player == null ? "0" : Numbers.grouped(figure(player, Statistic.MOB_KILLS, "mob_kills"));
            case "playtime" -> playtime(player);
            case "team", "team_name" -> team(player);
            case "ping" -> online == null ? "0" : String.valueOf(online.getPing());
            case "region" -> plugin.getConf().string("region-name", "NA East");
            case "server_name" -> plugin.getConf().string("server.name.normal", "OpenDonut");
            case "server_name_display" -> apply(player, plugin.getConf().string("server.name.display", "%opendonut_server_name%")
                    .replace("%opendonut_server_name_display%", ""));
            case "server_discord_link" -> plugin.getConf().string("discord-link", "");
            case "user_displayname", "displayname" -> online == null ? name(player) : plugin.getDisplay().displayNameRaw(online);
            case "user_nickname", "nickname" -> online == null ? name(player) : plugin.getDisplay().nickname(online);
            case "tag" -> online == null || plugin.getTags() == null ? "" : plugin.getTags().activeDisplay(online);
            case "tag_left" -> padded(online, true);
            case "tag_right" -> padded(online, false);
            case "afk" -> online != null && plugin.getAfk() != null && plugin.getAfk().isAfk(online)
                    ? plugin.getMessages().raw("afk.placeholder") : "";
            case "combat" -> online != null && plugin.getCombat() != null && plugin.getCombat().isTagged(online) ? "true" : "false";
            case "combat_seconds" -> online == null || plugin.getCombat() == null ? "0"
                    : String.valueOf(plugin.getCombat().secondsLeft(online));
            case "homes" -> player == null || plugin.getHomes() == null ? "0" : String.valueOf(plugin.getHomes().homes(player.getUniqueId()).size());
            case "homes_max" -> online == null || plugin.getHomes() == null ? "0" : limit(plugin.getHomes().limit(online));
            case "blocks_broken" -> player == null || plugin.getStats() == null ? "0"
                    : Numbers.grouped(plugin.getStats().counter(player.getUniqueId(), "blocks_broken"));
            case "blocks_placed" -> player == null || plugin.getStats() == null ? "0"
                    : Numbers.grouped(plugin.getStats().counter(player.getUniqueId(), "blocks_placed"));
            case "ffa_kills" -> player == null || plugin.getStats() == null ? "0"
                    : Numbers.grouped(plugin.getStats().counter(player.getUniqueId(), "ffa_kills"));
            default -> null;
        };
        if (value != null) {
            return value;
        }
        for (Resolver resolver : resolvers) {
            value = resolver.resolve(player, key);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    public String money(OfflinePlayer player) {
        if (player == null) {
            return "0";
        }
        if (plugin.getEconomy() == null) {
            return Numbers.compact(mirrored(player, "money"));
        }
        return plugin.getEconomy().available() ? Numbers.compact(plugin.getEconomy().balance(player)) : "0";
    }

    public String shards(OfflinePlayer player) {
        if (player == null) {
            return "0";
        }
        return plugin.getShards() == null ? Numbers.compact(mirrored(player, "shards"))
                : plugin.getShards().format(plugin.getShards().balance(player.getUniqueId()));
    }

    public String kills(OfflinePlayer player) {
        return player == null ? "0" : Numbers.grouped(figure(player, Statistic.PLAYER_KILLS, "kills"));
    }

    public String deaths(OfflinePlayer player) {
        return player == null ? "0" : Numbers.grouped(figure(player, Statistic.DEATHS, "deaths"));
    }

    public String playtime(OfflinePlayer player) {
        return player == null ? "0s" : Durations.formatShort(figure(player, Statistic.PLAY_ONE_MINUTE, "playtime") * 50L);
    }

    public String team(OfflinePlayer player) {
        Team team = player == null || plugin.getTeams() == null ? null : plugin.getTeams().teamOf(player.getUniqueId());
        return team == null ? plugin.getMessages().raw("teams.no-team") : team.getRawDisplayName();
    }

    /**
     * A vanilla statistic as the stats table records it in {@code column}: read from the stats
     * database while this server mirrors other servers' figures, else live from the player
     * (offline players from their stats file).
     */
    public long figure(OfflinePlayer player, Statistic statistic, String column) {
        StatsModule stats = plugin.getStats();
        if (stats != null && stats.isMirroring()) {
            return (long) stats.recorded(player.getUniqueId(), column);
        }
        return stat(player, statistic);
    }

    /**
     * A balance column ({@code money}, {@code shards}) from the stats database while this server
     * mirrors other servers' figures, for an edition without that currency; else 0.
     */
    private double mirrored(OfflinePlayer player, String column) {
        StatsModule stats = plugin.getStats();
        return stats != null && stats.isMirroring() ? stats.recorded(player.getUniqueId(), column) : 0D;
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
        String tag = player == null || plugin.getTags() == null ? "" : plugin.getTags().activeDisplay(player);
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

    /** {@code value} without a trailing {@code .0} when it is whole. */
    public static String raw(double value) {
        return value == Math.floor(value) ? String.valueOf((long) value) : String.valueOf(value);
    }
}
