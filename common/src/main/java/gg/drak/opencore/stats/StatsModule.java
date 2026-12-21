package gg.drak.opencore.stats;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.core.PlayerLifecycle;
import gg.drak.opencore.database.Database;
import gg.drak.opencore.placeholders.PlayerValues;
import gg.drak.opencore.util.Compat;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;

/**
 * Player statistics. OpenCore counts what vanilla does not total up (blocks broken and
 * placed, time spent AFK, kills in FFA regions) and keeps a per-player snapshot of vanilla figures (kills,
 * deaths, mob kills, playtime) and balances, so leaderboards can rank offline players
 * with one query. Snapshots are written on quit and every {@code stats.save-interval-seconds}.
 *
 * <p>Survival editions keep the snapshots in the main database. A lobby keeps its own there
 * too, unless {@code stats-database} points at the survival servers' database: with
 * {@code stats-database.record} off it only reads that, and {@linkplain #isMirroring() mirrors}
 * the figures the survival servers wrote, so it shows their stats and leaderboards without
 * its own play counting.
 */
public final class StatsModule implements Module, PlayerLifecycle.PlayerData, Listener {
    /** Columns leaderboards may sort by. */
    public static final Set<String> COLUMNS = Set.of("kills", "deaths", "mob_kills", "playtime", "blocks_broken",
            "blocks_placed", "afk_ms", "money", "shards", "ffa_kills");
    private static final Set<String> COUNTERS = Set.of("blocks_broken", "blocks_placed", "afk_ms", "ffa_kills");
    private static final String ROW = String.join(", ", COLUMNS);

    private final OpenCore plugin = OpenCore.getInstance();
    private final Map<UUID, Map<String, Long>> counters = new ConcurrentHashMap<>();
    /** Online players' rows as the stats database holds them, while mirroring. */
    private final Map<UUID, Map<String, Double>> mirrored = new ConcurrentHashMap<>();
    /** When each online player's current session on this server began, in epoch milliseconds. */
    private final Map<UUID, Long> sessions = new ConcurrentHashMap<>();
    /** Values other features add to the {@code /stats} menu, by {@code statsgui.yml} item key. */
    private final Map<String, Function<OfflinePlayer, String>> menuValues = new ConcurrentHashMap<>();
    /** Other features' statistics that a stats wipe also resets. */
    private final List<Consumer<UUID>> wipeListeners = new CopyOnWriteArrayList<>();
    /** Where the stats table lives: the lobby's survival stats database, or the main one. */
    @Getter
    private Database store;
    /** The lobby's survival stats database, when one is configured; this module owns and closes it. */
    private Database shared;
    private boolean recording = true;
    /** The stats table, with {@link #store}'s prefix. */
    @Getter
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

    /**
     * Whether this server reads its figures from other servers' records instead of counting
     * its own players' play: a lobby with {@code stats-database} enabled and {@code record} off.
     */
    public boolean isMirroring() {
        return !recording;
    }

    @Override
    public void enable() {
        ConfigurationSection separate = plugin.getDatabaseConf().section("stats-database");
        boolean separateEnabled = separate != null && separate.getBoolean("enabled", false);
        if (separateEnabled && plugin.survival()) {
            plugin.logWarning("stats-database in database-config.yml is only for lobbies; this server keeps its stats in the main database.");
        }
        if (separateEnabled && !plugin.survival()) {
            shared = new Database(separate, "OpenCore-Stats-Database");
            if (!shared.isUsable()) {
                plugin.logSevere("The stats database is not reachable. Check stats-database in database-config.yml; "
                        + "/stats and leaderboards will be empty until it is fixed.");
            }
            store = shared;
            recording = separate.getBoolean("record", true);
        } else {
            store = plugin.getDatabase();
            recording = true;
        }
        table = store.table("player_stats");
        if (recording) {
            createTable();
        }
        // First in line on quit, so the snapshot reads balances while they are still cached.
        plugin.getLifecycle().registerFirst(this);
        plugin.registerListener(this);
        if (plugin.getAfk() != null) {
            plugin.getAfk().onAfkEnded((uuid, millis) -> add(uuid, "afk_ms", millis));
        }
        long interval = Math.max(30, plugin.getConf().integer("stats.save-interval-seconds", 300)) * 20L;
        task = TaskManager.runTaskTimer(recording ? this::snapshotOnline : this::refreshMirrored, interval, interval);
        new StatsCommand();
        new LastOnlineCommand();
    }

    private void createTable() {
        store.schema("CREATE TABLE IF NOT EXISTS " + table + " (uuid VARCHAR(36) NOT NULL PRIMARY KEY, "
                + "name VARCHAR(16), kills BIGINT NOT NULL DEFAULT 0, deaths BIGINT NOT NULL DEFAULT 0, "
                + "mob_kills BIGINT NOT NULL DEFAULT 0, playtime BIGINT NOT NULL DEFAULT 0, "
                + "blocks_broken BIGINT NOT NULL DEFAULT 0, blocks_placed BIGINT NOT NULL DEFAULT 0, "
                + "afk_ms BIGINT NOT NULL DEFAULT 0, money DOUBLE NOT NULL DEFAULT 0, shards DOUBLE NOT NULL DEFAULT 0, "
                + "last_seen BIGINT NOT NULL DEFAULT 0, ffa_kills BIGINT NOT NULL DEFAULT 0)");
        store.tryStatement("ALTER TABLE " + table + " ADD COLUMN ffa_kills BIGINT NOT NULL DEFAULT 0");
        for (String column : COLUMNS) {
            store.tryStatement("CREATE INDEX " + table + "_" + column + " ON " + table + " (" + column + ")");
        }
    }

    @Override
    public void disable() {
        // Online players were already snapshotted by the lifecycle's unload, which also
        // dropped their counters; another snapshot here would write those counters as zero.
        if (task != null) {
            task.cancel();
            task = null;
        }
        if (shared != null) {
            shared.shutdown();
            shared = null;
        }
    }

    @Override
    public void load(UUID uuid, String name) {
        if (!recording) {
            Map<String, Double> row = Map.of();
            try {
                row = readRow(uuid);
            } catch (Database.DataException exception) {
                // The player still joins; their figures read 0 until the next refresh reaches the database.
                plugin.logWarning("Could not read " + name + "'s stats from the stats database: " + exception.getMessage());
            }
            mirrored.put(uuid, row);
            return;
        }
        Map<String, Long> values = new ConcurrentHashMap<>();
        store.queryOne("SELECT blocks_broken, blocks_placed, afk_ms, ffa_kills FROM " + table + " WHERE uuid = ?", row -> {
            values.put("blocks_broken", row.getLong(1));
            values.put("blocks_placed", row.getLong(2));
            values.put("afk_ms", row.getLong(3));
            values.put("ffa_kills", row.getLong(4));
            return null;
        }, uuid);
        counters.put(uuid, values);
    }

    /**
     * Starts the session clock. Players already online when the plugin enables keep their real
     * login time where the server knows it; on Spigot theirs counts from the enable.
     */
    @Override
    public void joined(Player player) {
        long login = Compat.loginTime(player);
        sessions.put(player.getUniqueId(), login > 0 ? login : System.currentTimeMillis());
    }

    /** How long an online player has been on this server since they joined, in milliseconds. */
    public long sessionMillis(Player player) {
        long now = System.currentTimeMillis();
        return Math.max(0L, now - sessions.getOrDefault(player.getUniqueId(), now));
    }

    @Override
    public void unload(Player player) {
        sessions.remove(player.getUniqueId());
        if (!recording) {
            mirrored.remove(player.getUniqueId());
            return;
        }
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
     * An OpenCore counter ({@code blocks_broken}, {@code blocks_placed}, {@code afk_ms}, {@code ffa_kills}).
     * Offline players are read from the database.
     */
    public long counter(UUID uuid, String counter) {
        if (!COUNTERS.contains(counter)) {
            return 0L;
        }
        if (!recording) {
            return (long) recorded(uuid, counter);
        }
        Map<String, Long> values = counters.get(uuid);
        if (values != null) {
            return values.getOrDefault(counter, 0L);
        }
        return store.supply(() -> store.queryOne(
                "SELECT " + counter + " FROM " + table + " WHERE uuid = ?", row -> row.getLong(1), uuid).orElse(0L)).join();
    }

    /**
     * The player's {@code column} (one of {@link #COLUMNS}) as the stats table holds it: cached
     * for online players while mirroring, otherwise read from the database, blocking. The main
     * thread never waits on the database: there an uncached player reads 0.
     */
    public double recorded(UUID uuid, String column) {
        if (!COLUMNS.contains(column)) {
            return 0D;
        }
        Map<String, Double> row = mirrored.get(uuid);
        if (row == null) {
            if (Bukkit.isPrimaryThread()) {
                return 0D;
            }
            try {
                row = store.supply(() -> readRow(uuid)).join();
            } catch (CompletionException exception) {
                return 0D;
            }
        }
        return row.getOrDefault(column, 0D);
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

    /** Re-reads online players' mirrored rows, picking up what the recording servers wrote since. */
    private void refreshMirrored() {
        List<UUID> online = Bukkit.getOnlinePlayers().stream().map(Player::getUniqueId).toList();
        store.run(() -> {
            try {
                for (UUID uuid : online) {
                    Map<String, Double> row = readRow(uuid);
                    mirrored.computeIfPresent(uuid, (key, old) -> row);
                }
            } catch (Database.DataException exception) {
                // Players keep the figures already read; the next refresh tries again.
                plugin.logWarning("Could not refresh stats from the stats database: " + exception.getMessage());
            }
        });
    }

    /** The player's row; every column is 0 when they have none. Blocks on the database. */
    private Map<String, Double> readRow(UUID uuid) {
        Map<String, Double> out = new HashMap<>();
        store.queryOne("SELECT " + ROW + " FROM " + table + " WHERE uuid = ?", row -> {
            for (String column : COLUMNS) {
                out.put(column, row.getDouble(column));
            }
            return null;
        }, uuid);
        return out;
    }

    /** Writes the player's current figures to the database. Main thread. Does nothing while mirroring. */
    public void snapshot(Player player) {
        if (!recording) {
            return;
        }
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
        store.run(() -> store.update(store.upsert(table, new String[]{"uuid"},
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
        return store.query("SELECT uuid, name, " + column + " FROM " + table
                        + " WHERE " + column + " > 0 ORDER BY " + column + " DESC LIMIT ?",
                row -> new Ranked(UUID.fromString(row.getString(1)), row.getString(2), row.getDouble(3)), limit);
    }

    public record Seen(UUID uuid, String name, long lastSeen) {
    }

    /**
     * Up to {@code limit} players by when they were last seen, newest first, leaving out
     * {@code skip} (players who are online now). A player's last snapshot is the one taken
     * when they quit, so for anyone offline {@code last_seen} is their log-off time.
     * Database thread or async.
     */
    public List<Seen> lastSeen(int limit, Set<UUID> skip) {
        return store.query("SELECT uuid, name, last_seen FROM " + table
                                + " WHERE last_seen > 0 ORDER BY last_seen DESC LIMIT ?",
                        row -> new Seen(UUID.fromString(row.getString(1)), row.getString(2), row.getLong(3)),
                        limit + skip.size())
                .stream()
                .filter(seen -> !skip.contains(seen.uuid()))
                .limit(limit)
                .toList();
    }

    /**
     * Resets a player's OpenCore counters (used by {@code /wipe}). A mirroring server leaves the
     * shared row alone: it belongs to the servers that record it.
     */
    public void wipe(UUID uuid) {
        if (recording) {
            Map<String, Long> values = counters.get(uuid);
            if (values != null) {
                values.clear();
            }
            store.run(() -> store.update("DELETE FROM " + table + " WHERE uuid = ?", uuid));
        }
        for (Consumer<UUID> listener : wipeListeners) {
            listener.accept(uuid);
        }
    }
}
