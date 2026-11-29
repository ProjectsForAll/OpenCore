package gg.drak.opencore.admin;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.Module;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.server.ServerCommandEvent;

/**
 * {@code strict-op}: only the names (or UUIDs) under {@code only-allow} may hold operator
 * status. Every other operator, online or offline, is de-opped and optionally banned.
 *
 * <p>Paper fires no event when op is granted, so the operator list is checked on a timer
 * ({@code check-interval-seconds}), on each join, and on the tick after any {@code /op}
 * command from a player, the console or RCON. Op granted another way, such as by a plugin
 * calling {@code setOp}, lasts until the next timed check.
 */
public final class StrictOpModule implements Module, Listener {
    private final OpenCore plugin = OpenCore.getInstance();
    private MyScheduledTask task;

    enum Action {
        /** Removes operator status only. */
        DROP,
        /** Removes operator status and bans the player through the server ban list. */
        BAN
    }

    @Override
    public void enable() {
        plugin.registerListener(this);
        schedule();
    }

    @Override
    public void reload() {
        schedule();
    }

    @Override
    public void disable() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void schedule() {
        disable();
        long ticks = Math.max(1, plugin.getConf().integer("strict-op.check-interval-seconds", 5)) * 20L;
        task = TaskManager.runTaskTimer(this::enforce, ticks, ticks);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        enforce();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
        afterOpCommand(event.getMessage());
    }

    /** Also covers RCON, whose event extends this one. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onServerCommand(ServerCommandEvent event) {
        afterOpCommand(event.getCommand());
    }

    /** Checks on the next tick, once the command has granted op. */
    private void afterOpCommand(String line) {
        String label = line.trim();
        if (label.startsWith("/")) {
            label = label.substring(1);
        }
        int space = label.indexOf(' ');
        label = (space < 0 ? label : label.substring(0, space)).toLowerCase(Locale.ROOT);
        if (label.equals("op") || label.endsWith(":op")) {
            TaskManager.runTaskLater(this::enforce, 1L);
        }
    }

    private void enforce() {
        if (!plugin.getConf().bool("strict-op.enabled", false)) {
            return;
        }
        Set<String> allowed = new HashSet<>();
        for (String entry : plugin.getConf().yaml().getStringList("strict-op.only-allow")) {
            allowed.add(entry.trim().toLowerCase(Locale.ROOT));
        }
        for (OfflinePlayer operator : new ArrayList<>(Bukkit.getOperators())) {
            if (!isAllowed(operator, allowed)) {
                punish(operator);
            }
        }
    }

    private static boolean isAllowed(OfflinePlayer operator, Set<String> allowed) {
        return allowed.contains(operator.getUniqueId().toString())
                || (operator.getName() != null && allowed.contains(operator.getName().toLowerCase(Locale.ROOT)));
    }

    private void punish(OfflinePlayer operator) {
        String name = operator.getName() == null ? operator.getUniqueId().toString() : operator.getName();
        Action action = action();
        operator.setOp(false);
        if (action == Action.BAN) {
            String reason = plugin.getMessages().raw("strict-op.ban-reason");
            Player online = operator.getPlayer();
            if (online != null) {
                TaskManager.runTask(online, () -> online.ban(reason, (Instant) null, "OpenCore strict-op", true));
            } else {
                operator.ban(reason, (Instant) null, "OpenCore strict-op");
            }
        }
        plugin.logWarning("strict-op: " + name + " held operator status without being in only-allow; action: " + action);
        if (plugin.getConf().bool("strict-op.on-non.warn-staff.enabled", true)) {
            String permission = plugin.getConf().string("strict-op.on-non.warn-staff.permission", "opencore.roles.staff.admin");
            for (Player staff : Bukkit.getOnlinePlayers()) {
                if (PermissionHelper.has(staff, permission)) {
                    plugin.getMessages().send(staff, "strict-op.warn-staff", "player", name, "action", action.name());
                }
            }
        }
    }

    /** The configured action; anything unrecognised falls back to {@link Action#DROP}. */
    private Action action() {
        String configured = plugin.getConf().string("strict-op.on-non.action", "DROP");
        try {
            return Action.valueOf(configured.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return Action.DROP;
        }
    }
}
