package gg.drak.opendonut.shards;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.core.PlayerLifecycle;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Pays shards for time played while not AFK: {@code shards.playtime-reward.amount} for every
 * {@code shards.playtime-reward.interval-seconds}.
 *
 * <p>Each player has their own timer, running from join to quit and paused while they are
 * AFK, so it only ever counts active time. Time towards the next payout carries over
 * between sessions ({@code shard_progress}), so short sessions still add up.
 */
public final class PlaytimeShardsModule implements Module, PlayerLifecycle.PlayerData {
    private static final long TICK_MILLIS = 5_000L;

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final ShardsModule shards = OpenDonut.getInstance().getShards();
    /** Unspent active milliseconds per online player. */
    private final Map<UUID, Long> progress = new ConcurrentHashMap<>();
    /** When each online player's time was last counted. */
    private final Map<UUID, Long> lastCounted = new ConcurrentHashMap<>();
    /** Each online, non-AFK player's counting timer. */
    private final Map<UUID, MyScheduledTask> timers = new ConcurrentHashMap<>();
    private String progressTable;

    @Override
    public void enable() {
        // In config-version 3 non-AFK playtime paid play credits; its carried-over time is kept.
        plugin.getDatabase().renameTable("play_credit_progress", "shard_progress");
        progressTable = plugin.getDatabase().table("shard_progress");
        plugin.getDatabase().schema("CREATE TABLE IF NOT EXISTS " + progressTable + " ("
                + "uuid VARCHAR(36) NOT NULL PRIMARY KEY, "
                + "millis BIGINT NOT NULL DEFAULT 0)");
        // Ahead of the shard balances, so shards earned in the final count on quit still
        // land in the cached balance before it is saved.
        plugin.getLifecycle().registerFirst(this);
        if (plugin.getAfk() != null) {
            plugin.getAfk().onAfkChanged(this::afkChanged);
        }
    }

    @Override
    public void disable() {
        timers.values().forEach(MyScheduledTask::cancel);
        timers.clear();
        for (Player player : Bukkit.getOnlinePlayers()) {
            saveProgress(player.getUniqueId());
        }
    }

    @Override
    public void load(UUID uuid, String name) {
        long millis = plugin.getDatabase().queryOne("SELECT millis FROM " + progressTable + " WHERE uuid = ?",
                row -> row.getLong(1), uuid).orElse(0L);
        progress.put(uuid, millis);
    }

    @Override
    public void joined(Player player) {
        if (plugin.getAfk() == null || !plugin.getAfk().isAfk(player)) {
            startTimer(player);
        }
    }

    @Override
    public void unload(Player player) {
        UUID uuid = player.getUniqueId();
        // A running timer means the player was active up to now; an AFK player has none.
        if (stopTimer(uuid)) {
            count(player, System.currentTimeMillis());
        }
        saveProgress(uuid);
        progress.remove(uuid);
        lastCounted.remove(uuid);
    }

    /** Counts the active time up to going AFK and stops the timer; restarts it on return. */
    private void afkChanged(Player player, boolean afk) {
        if (afk) {
            if (stopTimer(player.getUniqueId())) {
                count(player, System.currentTimeMillis());
            }
        } else if (player.isOnline() && progress.containsKey(player.getUniqueId())) {
            startTimer(player);
        }
    }

    private void startTimer(Player player) {
        UUID uuid = player.getUniqueId();
        lastCounted.put(uuid, System.currentTimeMillis());
        MyScheduledTask timer = TaskManager.runTaskTimer(player,
                () -> count(player, System.currentTimeMillis()), TICK_MILLIS / 50L, TICK_MILLIS / 50L);
        MyScheduledTask previous = timers.put(uuid, timer);
        if (previous != null) {
            previous.cancel();
        }
    }

    /** Cancels the player's timer, returning whether one was running. */
    private boolean stopTimer(UUID uuid) {
        MyScheduledTask timer = timers.remove(uuid);
        if (timer == null) {
            return false;
        }
        timer.cancel();
        return true;
    }

    /**
     * Adds the time since the player was last counted, unless the reward is off, and pays
     * out every whole interval of it. Only runs while the player is active.
     */
    private void count(Player player, long now) {
        UUID uuid = player.getUniqueId();
        Long last = lastCounted.put(uuid, now);
        if (last == null || !progress.containsKey(uuid) || !enabled()) {
            return;
        }
        long interval = Math.max(1L, plugin.getConf().number("shards.playtime-reward.interval-seconds", 600L)) * 1000L;
        long amount = Math.max(0L, plugin.getConf().number("shards.playtime-reward.amount", 1L));
        // A long server stall counts as at most two ticks, so lag never pays out a burst.
        long elapsed = Math.max(0L, Math.min(now - last, TICK_MILLIS * 2));
        long total = progress.merge(uuid, elapsed, Long::sum);
        if (total < interval) {
            return;
        }
        long earned = total / interval;
        progress.put(uuid, total % interval);
        saveProgress(uuid);
        if (amount > 0 && shards.give(uuid, earned * amount)) {
            plugin.getMessages().send(player, "shards.playtime-earned", "amount", shards.format(earned * amount));
        }
    }

    private boolean enabled() {
        return plugin.getConf().feature("shards") && plugin.getConf().bool("shards.playtime-reward.enabled", true);
    }

    private void saveProgress(UUID uuid) {
        Long millis = progress.get(uuid);
        if (millis == null) {
            return;
        }
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                plugin.getDatabase().upsert(progressTable, new String[]{"uuid"}, new String[]{"millis"}), uuid, millis));
    }
}
