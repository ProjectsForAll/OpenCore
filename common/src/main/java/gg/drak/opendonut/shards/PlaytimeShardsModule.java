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
 * <p>Time towards the next payout carries over between sessions ({@code shard_progress}),
 * so short sessions still add up.
 */
public final class PlaytimeShardsModule implements Module, PlayerLifecycle.PlayerData {
    private static final long TICK_MILLIS = 5_000L;

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final ShardsModule shards = OpenDonut.getInstance().getShards();
    /** Unspent active milliseconds per online player. */
    private final Map<UUID, Long> progress = new ConcurrentHashMap<>();
    /** When each online player's time was last counted. */
    private final Map<UUID, Long> lastCounted = new ConcurrentHashMap<>();
    private String progressTable;
    private MyScheduledTask task;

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
        task = TaskManager.runTaskTimer(this::tick, TICK_MILLIS / 50L, TICK_MILLIS / 50L);
    }

    @Override
    public void disable() {
        if (task != null) {
            task.cancel();
            task = null;
        }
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
        lastCounted.put(player.getUniqueId(), System.currentTimeMillis());
    }

    @Override
    public void unload(Player player) {
        UUID uuid = player.getUniqueId();
        count(player, System.currentTimeMillis());
        saveProgress(uuid);
        progress.remove(uuid);
        lastCounted.remove(uuid);
    }

    private void tick() {
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            count(player, now);
        }
    }

    /**
     * Adds the time since the player was last counted, unless they are AFK or the reward
     * is off, and pays out every whole interval of it.
     */
    private void count(Player player, long now) {
        UUID uuid = player.getUniqueId();
        Long last = lastCounted.put(uuid, now);
        if (last == null || !progress.containsKey(uuid)) {
            return;
        }
        if (!enabled() || (plugin.getAfk() != null && plugin.getAfk().isAfk(player))) {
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
