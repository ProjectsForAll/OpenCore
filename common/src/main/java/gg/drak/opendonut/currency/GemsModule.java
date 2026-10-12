package gg.drak.opendonut.currency;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.core.PlayerLifecycle;
import gg.drak.opendonut.economy.BalanceStore;
import gg.drak.opendonut.util.Numbers;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Gems: a whole-number currency earned by time played while not AFK
 * ({@code gems.accrual.amount} every {@code gems.accrual.x-millis}) and spent on gem crate
 * tokens. It cannot be paid between players.
 *
 * <p>Time towards the next gem carries over between sessions
 * ({@code play_credit_progress}), so short sessions still add up.
 */
public final class GemsModule implements Module, PlayerLifecycle.PlayerData {
    public static final String ADMIN = "opendonut.gems.admin";
    private static final long TICK_MILLIS = 5_000L;

    private final OpenDonut plugin = OpenDonut.getInstance();
    @Getter
    private BalanceStore store;
    /** Unspent active milliseconds per online player. */
    private final Map<UUID, Long> progress = new ConcurrentHashMap<>();
    /** When each online player's time was last counted. */
    private final Map<UUID, Long> lastCounted = new ConcurrentHashMap<>();
    private String progressTable;
    private MyScheduledTask task;

    @Override
    public void enable() {
        // Gems were called play credits in config-version 3, and their balances kept that table name.
        plugin.getDatabase().renameTable("play_credits", "gems");
        store = new BalanceStore("gems", plugin.getConf().integer("gems.starting", 0), true);
        store.createTable();
        progressTable = plugin.getDatabase().table("play_credit_progress");
        plugin.getDatabase().schema("CREATE TABLE IF NOT EXISTS " + progressTable + " ("
                + "uuid VARCHAR(36) NOT NULL PRIMARY KEY, "
                + "millis BIGINT NOT NULL DEFAULT 0)");
        // Registered before the store, so a gem earned in the final count on quit
        // still lands in the cached balance instead of a blocking database write.
        plugin.getLifecycle().register(this);
        plugin.getLifecycle().register(store);
        task = TaskManager.runTaskTimer(this::tick, TICK_MILLIS / 50L, TICK_MILLIS / 50L);
        new CurrencyCommand("gems", "gems", this::getStore, "gems", ADMIN);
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

    public long balance(UUID uuid) {
        return (long) store.get(uuid);
    }

    public String format(double amount) {
        return Numbers.compact(amount);
    }

    private void tick() {
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            count(player, now);
        }
    }

    /**
     * Adds the time since the player was last counted, unless they are AFK or the feature
     * is off, and pays out every whole interval of it.
     */
    private void count(Player player, long now) {
        UUID uuid = player.getUniqueId();
        Long last = lastCounted.put(uuid, now);
        if (last == null || !progress.containsKey(uuid)) {
            return;
        }
        if (!plugin.getConf().feature("gems") || (plugin.getAfk() != null && plugin.getAfk().isAfk(player))) {
            return;
        }
        long interval = Math.max(1_000L, plugin.getConf().number("gems.accrual.x-millis", 600_000L));
        long amount = Math.max(0L, plugin.getConf().number("gems.accrual.amount", 1L));
        // A long server stall counts as at most two ticks, so lag never pays out a burst.
        long elapsed = Math.max(0L, Math.min(now - last, TICK_MILLIS * 2));
        long total = progress.merge(uuid, elapsed, Long::sum);
        if (total < interval) {
            return;
        }
        long earned = total / interval;
        progress.put(uuid, total % interval);
        saveProgress(uuid);
        if (amount > 0 && store.deposit(uuid, earned * amount)) {
            plugin.getMessages().send(player, "gems.earned", "amount", format(earned * amount));
        }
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
