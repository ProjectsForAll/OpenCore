package gg.drak.opendonut.stats;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.core.PlayerLifecycle;
import gg.drak.opendonut.placeholders.PlayerValues;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;

/**
 * Player statistics. OpenDonut counts what vanilla does not total up (blocks broken and
 * placed, time spent AFK, kills in FFA regions) and keeps a per-player snapshot of vanilla figures (kills,
 * deaths, mob kills, playtime) and balances, so leaderboards can rank offline players
 * with one query. Snapshots are written on quit and every {@code stats.save-interval-seconds}.
 */
public final class StatsModule implements Module, PlayerLifecycle.PlayerData, Listener {
    /** Columns leaderboards may sort by. */
    public static final Set<String> COLUMNS = Set.of("kills", "deaths", "mob_kills", "playtime", "blocks_broken",
            "blocks_placed", "afk_ms", "money", "shards", "ffa_kills");
    private static final Set<String> COUNTERS = Set.of("blocks_broken", "blocks_placed", "afk_ms", "ffa_kills");

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final Map<UUID, Map<String, Long>> counters = new ConcurrentHashMap<>();
    /** Values other features add to the {@code /stats} menu, by {@code statsgui.yml} item key. */
    private final Map<String, Function<OfflinePlayer, String>> menuValues = new ConcurrentHashMap<>();
    /** Other features' statistics that a stats wipe also resets. */
    private final List<Consumer<UUID>> wipeListeners = new CopyOnWriteArrayList<>();
    private String table;
    private MyScheduledTask task;

    /**
     * Makes {@code key} available as an item in {@code guis/statsgui.yml}. {@code value} runs off
     * the main thread, so it may block on the database.
     */
    public void addMenuValue(String key, Function<OfflinePlayer, String> value) {
        menuValues.put(key, value);
    }

    Map<String, Function<OfflinePlayer, String>> menuValues() {
        return menuValues;
    }

    /** Runs {@code listener} whenever a player's stats are wiped, for statistics kept outside this module. */
    public void addWipeListener(Consumer<UUID> listener) {
        wipeListeners.add(listener);
    }

    @Override
    public void enable() {
        table = plugin.getDatabase().table("player_stats");
        plugin.getDatabase().schema("CREATE TABLE IF NOT EXISTS " + table + " (uuid VARCHAR(36) NOT NULL PRIMARY KEY, "
                + "name VARCHAR(16), kills BIGINT NOT NULL DEFAULT 0, deaths BIGINT NOT NULL DEFAULT 0, "
                + "mob_kills BIGINT NOT NULL DEFAULT 0, playtime BIGINT NOT NULL DEFAULT 0, "
                + "blocks_broken BIGINT NOT NULL DEFAULT 0, blocks_placed BIGINT NOT NULL DEFAULT 0, "
                + "afk_ms BIGINT NOT NULL DEFAULT 0, money DOUBLE NOT NULL DEFAULT 0, shards DOUBLE NOT NULL DEFAULT 0, "
                + "last_seen BIGINT NOT NULL DEFAULT 0, ffa_kills BIGINT NOT NULL DEFAULT 0)");
        plugin.getDatabase().tryStatement("ALTER TABLE " + table + " ADD COLUMN ffa_kills BIGINT NOT NULL DEFAULT 0");
        for (String column : COLUMNS) {
            plugin.getDatabase().tryStatement("CREATE INDEX " + table + "_" + column + " ON " + table + " (" + column + ")");
        }
        // First in line on quit, so the snapshot reads balances while they are still cached.
        plugin.getLifecycle().registerFirst(this);
        plugin.registerListener(this);
        if (plugin.getAfk() != null) {
            plugin.getAfk().onAfkEnded((uuid, millis) -> add(uuid, "afk_ms", millis));
        }
        long interval = Math.max(30, plugin.getConf().integer("stats.save-interval-seconds", 300)) * 20L;
        task = TaskManager.runTaskTimer(this::snapshotOnline, interval, interval);
        new StatsCommand();
    }

    @Override
    public void disable() {
        // Online players were already snapshotted by the lifecycle's unload, which also
        // dropped their counters; another snapshot here would write those counters as zero.
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    @Override
    public void load(UUID uuid, String name) {
        Map<String, Long> values = new ConcurrentHashMap<>();
        plugin.getDatabase().queryOne("SELECT blocks_broken, blocks_placed, afk_ms, ffa_kills FROM " + table + " WHERE uuid = ?", row -> {
            values.put("blocks_broken", row.getLong(1));
            values.put("blocks_placed", row.getLong(2));
            values.put("afk_ms", row.getLong(3));
            values.put("ffa_kills", row.getLong(4));
            return null;
        }, uuid);
        counters.put(uuid, values);
    }

    @Override
    public void unload(Player player) {
        snapshot(player);
        counters.remove(player.getUniqueId());
    }

    public void add(UUID uuid, String counter, long amount) {
        Map<String, Long> values = counters.get(uuid);
        if (values != null) {
            values.merge(counter, amount, Long::sum);
        }
    }

    /**
     * An OpenDonut counter ({@code blocks_broken}, {@code blocks_placed}, {@code afk_ms}, {@code ffa_kills}).
     * Offline players are read from the database.
     */
    public long counter(UUID uuid, String counter) {
        Map<String, Long> values = counters.get(uuid);
        if (values != null) {
            return values.getOrDefault(counter, 0L);
        }
        if (!COUNTERS.contains(counter)) {
            return 0L;
        }
        return plugin.getDatabase().supply(() -> plugin.getDatabase().queryOne(
                "SELECT " + counter + " FROM " + table + " WHERE uuid = ?", row -> row.getLong(1), uuid).orElse(0L)).join();
    }

    /** Time spent AFK, including the current AFK spell. */
    public long afkMillis(OfflinePlayer player) {
        return counter(player.getUniqueId(), "afk_ms");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        add(event.getPlayer().getUniqueId(), "blocks_broken", 1);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        add(event.getPlayer().getUniqueId(), "blocks_placed", 1);
    }

    private void snapshotOnline() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            snapshot(player);
        }
    }

    /** Writes the player's current figures to the database. Main thread. */
    public void snapshot(Player player) {
        UUID uuid = player.getUniqueId();
        Map<String, Long> values = counters.getOrDefault(uuid, Map.of());
        Object[] params = {
                uuid, player.getName(),
                PlayerValues.stat(player, Statistic.PLAYER_KILLS),
                PlayerValues.stat(player, Statistic.DEATHS),
                PlayerValues.stat(player, Statistic.MOB_KILLS),
                PlayerValues.stat(player, Statistic.PLAY_ONE_MINUTE),
                values.getOrDefault("blocks_broken", 0L),
                values.getOrDefault("blocks_placed", 0L),
                values.getOrDefault("afk_ms", 0L),
                values.getOrDefault("ffa_kills", 0L),
                plugin.getEconomy() != null && plugin.getEconomy().available() ? plugin.getEconomy().balance(player) : 0D,
                plugin.getShards() == null ? 0D : (double) plugin.getShards().balance(uuid),
                System.currentTimeMillis()
        };
        plugin.getDatabase().run(() -> plugin.getDatabase().update(plugin.getDatabase().upsert(table, new String[]{"uuid"},
                new String[]{"name", "kills", "deaths", "mob_kills", "playtime", "blocks_broken", "blocks_placed",
                        "afk_ms", "ffa_kills", "money", "shards", "last_seen"}), params));
    }

    public record Ranked(UUID uuid, String name, double value) {
    }

    /** The top {@code limit} players by {@code column} (one of {@link #COLUMNS}). Database thread or async. */
    public List<Ranked> top(String column, int limit) {
        if (!COLUMNS.contains(column)) {
            return List.of();
        }
        return plugin.getDatabase().query("SELECT uuid, name, " + column + " FROM " + table
                        + " WHERE " + column + " > 0 ORDER BY " + column + " DESC LIMIT ?",
                row -> new Ranked(UUID.fromString(row.getString(1)), row.getString(2), row.getDouble(3)), limit);
    }

    /** Resets a player's OpenDonut counters (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        Map<String, Long> values = counters.get(uuid);
        if (values != null) {
            values.clear();
        }
        plugin.getDatabase().run(() -> plugin.getDatabase().update("DELETE FROM " + table + " WHERE uuid = ?", uuid));
        for (Consumer<UUID> listener : wipeListeners) {
            listener.accept(uuid);
        }
    }
}
