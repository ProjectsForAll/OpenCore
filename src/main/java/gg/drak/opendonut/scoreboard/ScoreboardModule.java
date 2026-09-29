package gg.drak.opendonut.scoreboard;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.integration.Integrations;
import gg.drak.opendonut.settings.Setting;
import gg.drak.opendonut.teams.Team;
import gg.drak.opendonut.util.Text;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import io.papermc.paper.scoreboard.numbers.NumberFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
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
 * The sidebar and team nametag colours, built only on Paper's scoreboard API (no packets
 * or server internals), so it keeps working across Minecraft updates.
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

    private final DonutSMPCore plugin;
    private final Map<UUID, Scoreboard> boards = new ConcurrentHashMap<>();
    private MyScheduledTask updater;

    public ScoreboardModule(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        plugin.registerListener(this);
        plugin.playerSettings().onChange((player, setting) -> {
            if (setting == Setting.SCOREBOARD) {
                updateSidebar(player);
            }
        });
        if (plugin.teams() != null) {
            plugin.teams().onChange(uuid -> TaskManager.runTask(this::recolorAll));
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
        long interval = Math.max(5, plugin.conf().integer("scoreboard.update-interval-ticks", 20));
        updater = TaskManager.runTaskTimer(() -> {
            if (!plugin.conf().feature("scoreboard")) {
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
        if (!plugin.conf().feature("scoreboard")) {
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
        boolean show = plugin.conf().feature("scoreboard") && plugin.playerSettings().is(player, Setting.SCOREBOARD);
        if (!show) {
            if (objective != null) {
                objective.unregister();
            }
            return;
        }
        List<String> lines = plugin.conf().yaml().getStringList("scoreboard.lines");
        if (objective == null) {
            objective = board.registerNewObjective("od_sidebar", Criteria.DUMMY, Text.component(title(player)));
            objective.setDisplaySlot(DisplaySlot.SIDEBAR);
            objective.numberFormat(NumberFormat.blank());
        } else {
            objective.displayName(Text.component(title(player)));
        }
        // Each line is its own score entry; entries are invisible and the text is the
        // custom name, so two lines with the same text never collapse into one.
        for (String entry : board.getEntries()) {
            if (entry.startsWith("§") && entry.length() <= 4 && entryIndex(entry) >= lines.size()) {
                board.resetScores(entry);
            }
        }
        for (int i = 0; i < lines.size(); i++) {
            String entry = entry(i);
            var score = objective.getScore(entry);
            score.setScore(lines.size() - i);
            score.customName(Text.component(fill(player, lines.get(i))));
        }
    }

    private String title(Player player) {
        return fill(player, plugin.conf().string("scoreboard.title", "&lOpenDonut"));
    }

    private String fill(Player player, String text) {
        return Integrations.placeholders(player, plugin.values().apply(player, text));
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
        if (!plugin.conf().feature("scoreboard")) {
            return;
        }
        NamedTextColor member = color(plugin.conf().string("team-colors.member", "&a"));
        NamedTextColor enemy = color(plugin.conf().string("team-colors.enemy", "&c"));
        NamedTextColor none = color(plugin.conf().string("team-colors.no-team", "&7"));
        for (Map.Entry<UUID, Scoreboard> viewerEntry : boards.entrySet()) {
            Scoreboard board = viewerEntry.getValue();
            Team viewerTeam = plugin.teams() == null ? null : plugin.teams().teamOf(viewerEntry.getKey());
            org.bukkit.scoreboard.Team memberTeam = board.getTeam(MEMBER);
            org.bukkit.scoreboard.Team enemyTeam = board.getTeam(ENEMY);
            org.bukkit.scoreboard.Team noneTeam = board.getTeam(NONE);
            if (memberTeam == null || enemyTeam == null || noneTeam == null) {
                continue;
            }
            memberTeam.color(member);
            enemyTeam.color(enemy);
            noneTeam.color(none);
            for (Player other : Bukkit.getOnlinePlayers()) {
                Team otherTeam = plugin.teams() == null ? null : plugin.teams().teamOf(other.getUniqueId());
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

    private static NamedTextColor color(String code) {
        TextColor color = Text.component(code + "x").color();
        return color == null ? NamedTextColor.WHITE : NamedTextColor.nearestTo(color);
    }
}
