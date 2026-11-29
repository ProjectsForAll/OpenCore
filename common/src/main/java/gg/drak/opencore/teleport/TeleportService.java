package gg.drak.opencore.teleport;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.integration.Integrations;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

/**
 * Player-initiated teleports (homes, warps, spawn, TPA, RTP) with a stand-still warmup.
 *
 * <p>The warmup is {@code tpa.teleport-countdown} seconds; zero or less teleports at once,
 * as does holding {@code opencore.teleport.bypass-warmup}. Moving to another block or
 * taking damage during the warmup cancels it. Guards registered by other features (such
 * as the combat tag) can refuse a teleport before the warmup starts.
 */
public final class TeleportService implements Listener {
    public static final String BYPASS_WARMUP = "opencore.teleport.bypass-warmup";

    private final OpenCore plugin = OpenCore.getInstance();
    private final Map<UUID, Warmup> pending = new ConcurrentHashMap<>();
    private final List<Function<Player, String>> guards = new CopyOnWriteArrayList<>();

    /**
     * Adds a guard that returns a {@code messages.yml} path explaining why the player may
     * not teleport right now, or null to allow it.
     */
    public void addGuard(Function<Player, String> guard) {
        guards.add(guard);
    }

    /** Warmup teleport that sends {@code doneMessage} (a messages.yml path) on arrival. */
    public void teleport(Player player, Supplier<Location> destination, String doneMessage, Object... placeholders) {
        teleport(player, destination, success -> {
            if (success && doneMessage != null) {
                plugin.getMessages().send(player, doneMessage, placeholders);
            }
        });
    }

    /**
     * Warmup teleport. {@code destination} is read when the warmup ends, so a moving
     * target (another player) is followed. {@code after} runs on the player's thread with
     * whether the teleport happened.
     */
    public void teleport(Player player, Supplier<Location> destination, Consumer<Boolean> after) {
        if (Integrations.inDungeonWorld(player.getLocation())) {
            plugin.getMessages().send(player, "teleport.dungeon-blocked");
            after.accept(false);
            return;
        }
        for (Function<Player, String> guard : guards) {
            String refusal = guard.apply(player);
            if (refusal != null) {
                plugin.getMessages().send(player, refusal);
                after.accept(false);
                return;
            }
        }
        cancel(player, false);
        int seconds = PermissionHelper.has(player, BYPASS_WARMUP) ? 0 : plugin.getConf().integer("tpa.teleport-countdown", 5);
        if (seconds <= 0) {
            go(player, destination, after, true);
            return;
        }
        Warmup warmup = new Warmup(Compat.blockLocation(player.getLocation()), seconds, after);
        pending.put(player.getUniqueId(), warmup);
        MyScheduledTask[] holder = new MyScheduledTask[1];
        holder[0] = TaskManager.runTaskTimer(player, () -> {
            Warmup current = pending.get(player.getUniqueId());
            if (current != warmup || !player.isOnline()) {
                holder[0].cancel();
                return;
            }
            if (warmup.remaining <= 0) {
                holder[0].cancel();
                pending.remove(player.getUniqueId(), warmup);
                go(player, destination, after, true);
                return;
            }
            plugin.getMessages().actionBar(player, "teleport.countdown", "seconds", warmup.remaining);
            warmup.remaining--;
        }, 1L, 20L);
        warmup.task = holder[0];
    }

    /** Teleports now, skipping guards and warmup. */
    public void teleportNow(Player player, Location destination, Consumer<Boolean> after) {
        cancel(player, false);
        go(player, () -> destination, after, false);
    }

    public boolean isWarmingUp(Player player) {
        return pending.containsKey(player.getUniqueId());
    }

    public void cancel(Player player, boolean notify) {
        Warmup warmup = pending.remove(player.getUniqueId());
        if (warmup == null) {
            return;
        }
        if (warmup.task != null) {
            warmup.task.cancel();
        }
        if (notify) {
            plugin.getMessages().send(player, "teleport.cancelled");
            plugin.getMessages().actionBar(player, "teleport.cancelled-actionbar");
        }
        warmup.after.accept(false);
    }

    /**
     * {@code guarded} teleports refuse players in DungeonQuest's dungeons world (a warmup can
     * outlast the start of a run) and destinations inside it (a TPA target may have entered a
     * run by the time the warmup ends). Players only enter and leave dungeons through DungeonQuest.
     */
    private void go(Player player, Supplier<Location> destination, Consumer<Boolean> after, boolean guarded) {
        if (guarded && Integrations.inDungeonWorld(player.getLocation())) {
            after.accept(false);
            return;
        }
        Location target;
        try {
            target = destination.get();
        } catch (RuntimeException exception) {
            target = null;
        }
        if (target == null || target.getWorld() == null || guarded && Integrations.inDungeonWorld(target)) {
            plugin.getMessages().send(player, "teleport.destination-unavailable");
            after.accept(false);
            return;
        }
        Compat.teleportAsync(player, target, PlayerTeleportEvent.TeleportCause.PLUGIN).whenComplete((success, error) ->
                TaskManager.runTask(player, () -> after.accept(error == null && Boolean.TRUE.equals(success))));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Warmup warmup = pending.get(event.getPlayer().getUniqueId());
        if (warmup == null) {
            return;
        }
        Location to = event.getTo();
        if (to.getBlockX() != warmup.start.getBlockX()
                || to.getBlockY() != warmup.start.getBlockY()
                || to.getBlockZ() != warmup.start.getBlockZ()
                || to.getWorld() != warmup.start.getWorld()) {
            cancel(event.getPlayer(), true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && pending.containsKey(player.getUniqueId())) {
            cancel(player, true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cancel(event.getPlayer(), false);
    }

    private static final class Warmup {
        private final Location start;
        private final Consumer<Boolean> after;
        private int remaining;
        private MyScheduledTask task;

        private Warmup(Location start, int seconds, Consumer<Boolean> after) {
            this.start = start;
            this.remaining = seconds;
            this.after = after;
        }
    }
}
