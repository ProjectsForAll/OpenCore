package gg.drak.opendonut.admin;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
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
import org.bukkit.event.player.PlayerJoinEvent;

/**
 * {@code strict-op}: only the names (or UUIDs) under {@code only-allow} may hold operator
 * status. Every other operator, online or offline, is de-opped and optionally banned.
 *
 * <p>Bukkit fires no event when op is granted, so the operator list is checked every
 * second and on each join; a {@code /op} lasts at most a second.
 */
public final class StrictOpModule implements Module, Listener {
    private final OpenDonut plugin = OpenDonut.getInstance();

    enum Action {
        /** Removes operator status only. */
        DROP,
        /** Removes operator status and bans the player through the server ban list. */
        BAN
    }

    @Override
    public void enable() {
        plugin.registerListener(this);
        TaskManager.runTaskTimer(this::enforce, 20L, 20L);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        enforce();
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
                TaskManager.runTask(online, () -> online.ban(reason, (Instant) null, "OpenDonut strict-op", true));
            } else {
                operator.ban(reason, (Instant) null, "OpenDonut strict-op");
            }
        }
        plugin.logWarning("strict-op: " + name + " held operator status without being in only-allow; action: " + action);
        if (plugin.getConf().bool("strict-op.on-non.warn-staff.enabled", true)) {
            String permission = plugin.getConf().string("strict-op.on-non.warn-staff.permission", "opendonut.roles.staff.admin");
            for (Player staff : Bukkit.getOnlinePlayers()) {
                if (staff.hasPermission(permission)) {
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
