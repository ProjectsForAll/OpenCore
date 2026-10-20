package gg.drak.opendonut.currency;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.PlayerLifecycle;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;

/**
 * Pays gems for time spent AFK: {@code gems.afk-reward.amount} for every
 * {@code gems.afk-reward.interval-seconds}. Each player has their own timer, running from
 * join to quit. Counted time adds up within a session and is dropped on quit.
 */
final class AfkGemReward implements PlayerLifecycle.PlayerData {
    private static final long TICK_MILLIS = 5_000L;

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final GemsModule gems;
    /** AFK milliseconds not yet paid out, per online player. */
    private final Map<UUID, Long> progress = new ConcurrentHashMap<>();
    /** When each online player's time was last counted. */
    private final Map<UUID, Long> lastCounted = new ConcurrentHashMap<>();
    /** Each online player's counting timer. */
    private final Map<UUID, MyScheduledTask> timers = new ConcurrentHashMap<>();

    AfkGemReward(GemsModule gems) {
        this.gems = gems;
    }

    void stop() {
        timers.values().forEach(MyScheduledTask::cancel);
        timers.clear();
    }

    @Override
    public void load(UUID uuid, String name) {
        progress.put(uuid, 0L);
    }

    @Override
    public void joined(Player player) {
        UUID uuid = player.getUniqueId();
        lastCounted.put(uuid, System.currentTimeMillis());
        MyScheduledTask timer = TaskManager.runTaskTimer(player,
                () -> count(player, System.currentTimeMillis()), TICK_MILLIS / 50L, TICK_MILLIS / 50L);
        MyScheduledTask previous = timers.put(uuid, timer);
        if (previous != null) {
            previous.cancel();
        }
    }

    @Override
    public void unload(Player player) {
        UUID uuid = player.getUniqueId();
        MyScheduledTask timer = timers.remove(uuid);
        if (timer != null) {
            timer.cancel();
        }
        count(player, System.currentTimeMillis());
        progress.remove(uuid);
        lastCounted.remove(uuid);
    }

    /** Adds the time since the player was last counted if they are AFK, and pays each whole interval of it. */
    private void count(Player player, long now) {
        UUID uuid = player.getUniqueId();
        Long last = lastCounted.put(uuid, now);
        if (last == null || !progress.containsKey(uuid) || !enabled()) {
            return;
        }
        if (plugin.getAfk() == null || !plugin.getAfk().isAfk(player)) {
            return;
        }
        long interval = Math.max(1, plugin.getConf().number("gems.afk-reward.interval-seconds", 600)) * 1000L;
        long amount = Math.max(0, plugin.getConf().number("gems.afk-reward.amount", 1));
        // A long server stall counts as at most two ticks, so lag never pays out a burst.
        long elapsed = Math.max(0L, Math.min(now - last, TICK_MILLIS * 2));
        long total = progress.merge(uuid, elapsed, Long::sum);
        if (total < interval) {
            return;
        }
        long earned = total / interval * amount;
        progress.put(uuid, total % interval);
        if (earned > 0 && gems.give(uuid, earned)) {
            plugin.getMessages().send(player, "gems.earned", "amount", gems.format(earned));
        }
    }

    private boolean enabled() {
        return plugin.getConf().feature("gems") && plugin.getConf().bool("gems.afk-reward.enabled", true);
    }
}
