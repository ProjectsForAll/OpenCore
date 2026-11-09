package gg.drak.opendonut.scoreboard;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.integration.Integrations;
import gg.drak.opendonut.settings.Setting;
import gg.drak.opendonut.teams.Team;
import gg.drak.opendonut.util.Compat;
import gg.drak.opendonut.util.Text;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

/**
 * The sidebar and team nametag colours, built only on the Bukkit scoreboard API (no
 * packets or server internals), so it keeps working across Minecraft updates.
 *
 * <p>Every player gets their own scoreboard. Its sidebar shows {@code scoreboard.lines}
 * with {@code %opendonut_*%} and PlaceholderAPI placeholders filled in; its teams colour
 * other players' names as teammates, enemies (in another team) or teamless, using
 * {@code team-colors}.
 */
public final class ScoreboardModule implements Module, Listener {
    private static final String MEMBER = "od_member";
    private static final String ENEMY = "od_enemy";
    private static final String NONE = "od_none";
    /** Name prefix of the per-line sidebar teams. */
    private static final String LINE = "od_line_";
    /**
     * Spigot's caps on objective titles and team prefixes, colour codes included (Paper has
     * none). Text is only shortened to fit when the server rejects the full version.
     */
    private static final int TITLE_LIMIT = 128;
    private static final int PREFIX_LIMIT = 64;

    /** Paper's blank score number format (1.20.3+), which hides the red numbers on the right. */
    private static final Object BLANK_NUMBERS = blankNumbers();
    private static final Method NUMBER_FORMAT = BLANK_NUMBERS == null ? null
            : Compat.method(Objective.class, "numberFormat", numberFormatType());

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final Map<UUID, Scoreboard> boards = new ConcurrentHashMap<>();
    private MyScheduledTask updater;

    @Override
    public void enable() {
        plugin.registerListener(this);
        plugin.getPlayerSettings().onChange((player, setting) -> {
            if (setting == Setting.SCOREBOARD) {
                updateSidebar(player);
            }
        });
        if (plugin.getTeams() != null) {
            plugin.getTeams().onChange(uuid -> TaskManager.runTask(this::recolorAll));
        }
        schedule();
        for (Player player : Bukkit.getOnlinePlayers()) {
            attach(player);
        }
        recolorAll();
    }

    @Override
    public void reload() {
        if (updater != null) {
            updater.cancel();
        }
        schedule();
        for (Player player : Bukkit.getOnlinePlayers()) {
            updateSidebar(player);
        }
    }

    @Override
    public void disable() {
        if (updater != null) {
            updater.cancel();
        }
        Scoreboard main = Bukkit.getScoreboardManager().getMainScoreboard();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (boards.containsKey(player.getUniqueId())) {
                player.setScoreboard(main);
            }
        }
        boards.clear();
    }

    private void schedule() {
        long interval = Math.max(5, plugin.getConf().integer("scoreboard.update-interval-ticks", 20));
        updater = TaskManager.runTaskTimer(() -> {
            if (!plugin.getConf().feature("scoreboard")) {
                return;
            }
            for (Player player : Bukkit.getOnlinePlayers()) {
                updateSidebar(player);
            }
        }, interval, interval);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        attach(event.getPlayer());
        recolorAll();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        boards.remove(event.getPlayer().getUniqueId());
        String name = event.getPlayer().getName();
        for (Scoreboard board : boards.values()) {
            for (String key : List.of(MEMBER, ENEMY, NONE)) {
                org.bukkit.scoreboard.Team team = board.getTeam(key);
                if (team != null) {
                    team.removeEntry(name);
                }
            }
        }
    }

    private void attach(Player player) {
        if (!plugin.getConf().feature("scoreboard")) {
            return;
        }
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        for (String key : List.of(MEMBER, ENEMY, NONE)) {
            board.registerNewTeam(key);
        }
        boards.put(player.getUniqueId(), board);
        player.setScoreboard(board);
        updateSidebar(player);
    }

    private void updateSidebar(Player player) {
        Scoreboard board = boards.get(player.getUniqueId());
        if (board == null) {
            return;
        }
        Objective objective = board.getObjective("od_sidebar");
        boolean show = plugin.getConf().feature("scoreboard") && plugin.getPlayerSettings().is(player, Setting.SCOREBOARD);
        if (!show) {
            if (objective != null) {
                objective.unregister();
            }
            return;
        }
        List<String> lines = plugin.getConf().yaml().getStringList("scoreboard.lines");
        String title = title(player);
        if (objective == null) {
            try {
                objective = board.registerNewObjective("od_sidebar", Criteria.DUMMY, Text.legacy(title));
            } catch (IllegalArgumentException tooLong) {
                objective = board.registerNewObjective("od_sidebar", Criteria.DUMMY, Text.legacy(title, TITLE_LIMIT));
            }
            objective.setDisplaySlot(DisplaySlot.SIDEBAR);
            hideNumbers(objective);
        } else {
            try {
                objective.setDisplayName(Text.legacy(title));
            } catch (IllegalArgumentException tooLong) {
                objective.setDisplayName(Text.legacy(title, TITLE_LIMIT));
            }
        }
        // Each line is its own score entry. Entries are invisible colour codes and the text
        // is the prefix of a team holding only that entry, so two lines with the same text
        // never collapse into one.
        for (String entry : board.getEntries()) {
            if (entry.startsWith("§") && entry.length() <= 4 && entryIndex(entry) >= lines.size()) {
                board.resetScores(entry);
                org.bukkit.scoreboard.Team line = board.getTeam(LINE + entryIndex(entry));
                if (line != null) {
                    line.unregister();
                }
            }
        }
        for (int i = 0; i < lines.size(); i++) {
            String entry = entry(i);
            org.bukkit.scoreboard.Team line = board.getTeam(LINE + i);
            if (line == null) {
                line = board.registerNewTeam(LINE + i);
                line.addEntry(entry);
            }
            String text = fill(player, lines.get(i));
            try {
                line.setPrefix(Text.legacy(text));
            } catch (IllegalArgumentException tooLong) {
                line.setPrefix(Text.legacy(text, PREFIX_LIMIT));
            }
            objective.getScore(entry).setScore(lines.size() - i);
        }
    }

    private static void hideNumbers(Objective objective) {
        if (NUMBER_FORMAT == null) {
            return;
        }
        try {
            NUMBER_FORMAT.invoke(objective, BLANK_NUMBERS);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // The numbers stay visible.
        }
    }

    private static Class<?> numberFormatType() {
        try {
            return Class.forName("io.papermc.paper.scoreboard.numbers.NumberFormat");
        } catch (ClassNotFoundException | LinkageError missing) {
            return null;
        }
    }

    private static Object blankNumbers() {
        Class<?> type = numberFormatType();
        try {
            return type == null ? null : type.getMethod("blank").invoke(null);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException missing) {
            return null;
        }
    }

    private String title(Player player) {
        return fill(player, plugin.getConf().string("scoreboard.title", "&lOpenDonut"));
    }

    private String fill(Player player, String text) {
        return Integrations.placeholders(player, plugin.getValues().apply(player, text));
    }

    private static String entry(int index) {
        String hex = Integer.toHexString(index);
        StringBuilder out = new StringBuilder();
        for (char c : hex.toCharArray()) {
            out.append('§').append(c);
        }
        return out.toString();
    }

    private static int entryIndex(String entry) {
        try {
            return Integer.parseInt(entry.replace("§", ""), 16);
        } catch (NumberFormatException exception) {
            return Integer.MAX_VALUE;
        }
    }

    /** Re-files every online player into each viewer's member/enemy/teamless team. */
    public void recolorAll() {
        if (!plugin.getConf().feature("scoreboard")) {
            return;
        }
        ChatColor member = color(plugin.getConf().string("team-colors.member", "&a"));
        ChatColor enemy = color(plugin.getConf().string("team-colors.enemy", "&c"));
        ChatColor none = color(plugin.getConf().string("team-colors.no-team", "&7"));
        for (Map.Entry<UUID, Scoreboard> viewerEntry : boards.entrySet()) {
            Scoreboard board = viewerEntry.getValue();
            Team viewerTeam = plugin.getTeams() == null ? null : plugin.getTeams().teamOf(viewerEntry.getKey());
            org.bukkit.scoreboard.Team memberTeam = board.getTeam(MEMBER);
            org.bukkit.scoreboard.Team enemyTeam = board.getTeam(ENEMY);
            org.bukkit.scoreboard.Team noneTeam = board.getTeam(NONE);
            if (memberTeam == null || enemyTeam == null || noneTeam == null) {
                continue;
            }
            memberTeam.setColor(member);
            enemyTeam.setColor(enemy);
            noneTeam.setColor(none);
            for (Player other : Bukkit.getOnlinePlayers()) {
                Team otherTeam = plugin.getTeams() == null ? null : plugin.getTeams().teamOf(other.getUniqueId());
                org.bukkit.scoreboard.Team target;
                if (otherTeam == null) {
                    target = noneTeam;
                } else if (viewerTeam != null && otherTeam == viewerTeam) {
                    target = memberTeam;
                } else {
                    target = enemyTeam;
                }
                if (!target.hasEntry(other.getName())) {
                    target.addEntry(other.getName());
                }
            }
        }
    }

    /** The team colour closest to the first colour in {@code code}; teams only take the 16 named colours. */
    private static ChatColor color(String code) {
        TextColor color = Text.component(code + "x").color();
        NamedTextColor named = color == null ? NamedTextColor.WHITE : NamedTextColor.nearestTo(color);
        return ChatColor.valueOf(NamedTextColor.NAMES.key(named).toUpperCase(java.util.Locale.ROOT));
    }
}
