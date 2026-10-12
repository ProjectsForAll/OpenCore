package gg.drak.opendonut.shards;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.PlayerLifecycle;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Pays shards for time spent AFK: {@code shards.afk-reward.amount} for every
 * {@code shards.afk-reward.interval-seconds} of AFK time. With
 * {@code shards.afk-reward.include-playtime}, time spent playing counts too. Counted time
 * adds up within a session and is dropped on quit.
 */
final class AfkShardReward implements PlayerLifecycle.PlayerData {
    private static final long TICK_MILLIS = 5_000L;

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final ShardsModule shards = OpenDonut.getInstance().getShards();
    /** AFK milliseconds not yet paid out, per online player. */
    private final Map<UUID, Long> progress = new ConcurrentHashMap<>();
    /** When each online player's time was last counted. */
    private final Map<UUID, Long> lastCounted = new ConcurrentHashMap<>();
    private MyScheduledTask task;

    void start() {
        task = TaskManager.runTaskTimer(this::tick, TICK_MILLIS / 50L, TICK_MILLIS / 50L);
    }

    void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    @Override
    public void load(UUID uuid, String name) {
        progress.put(uuid, 0L);
    }

    @Override
    public void joined(Player player) {
        lastCounted.put(player.getUniqueId(), System.currentTimeMillis());
    }

    @Override
    public void unload(Player player) {
        count(player, System.currentTimeMillis());
        progress.remove(player.getUniqueId());
        lastCounted.remove(player.getUniqueId());
    }

    private void tick() {
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            count(player, now);
        }
    }

    /** Adds the time since the player was last counted if they are AFK, and pays each whole interval of it. */
    private void count(Player player, long now) {
        UUID uuid = player.getUniqueId();
        Long last = lastCounted.put(uuid, now);
        if (last == null || !progress.containsKey(uuid) || !enabled()) {
            return;
        }
        boolean includePlaytime = plugin.getConf().bool("shards.afk-reward.include-playtime", false);
        boolean afk = plugin.getAfk() != null && plugin.getAfk().isAfk(player);
        if (!afk && !includePlaytime) {
            return;
        }
        long interval = Math.max(1, plugin.getConf().number("shards.afk-reward.interval-seconds", 600)) * 1000L;
        long amount = Math.max(0, plugin.getConf().number("shards.afk-reward.amount", 1));
        // A long server stall counts as at most two ticks, so lag never pays out a burst.
        long elapsed = Math.max(0L, Math.min(now - last, TICK_MILLIS * 2));
        long total = progress.merge(uuid, elapsed, Long::sum);
        if (total < interval) {
            return;
        }
        long earned = total / interval * amount;
        progress.put(uuid, total % interval);
        if (earned > 0 && shards.give(uuid, earned)) {
            plugin.getMessages().send(player, includePlaytime ? "shards.playtime-earned" : "shards.afk-earned",
                    "amount", shards.format(earned));
        }
    }

    private boolean enabled() {
        return plugin.getConf().feature("shards") && plugin.getConf().bool("shards.afk-reward.enabled", true);
    }
}
