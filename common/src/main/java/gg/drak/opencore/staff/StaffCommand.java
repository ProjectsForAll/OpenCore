package gg.drak.opencore.staff;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.util.Players;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * A staff command that acts on the sender or, with {@code opencore.staff.others},
 * on another player who may be offline.
 */
abstract class StaffCommand extends OcCommand {
    protected final StaffModule staff = OpenCore.getInstance().getStaff();

    protected StaffCommand(String name) {
        super(name);
    }

    /** Who the command targets. {@code online} is null when the player is offline. */
    record Target(OfflinePlayer offline, Player online) {
        String name() {
            return offline.getName() == null ? offline.getUniqueId().toString() : offline.getName();
        }

        boolean isSelf(CommandSender sender) {
            return sender instanceof Player player && player.getUniqueId().equals(offline.getUniqueId());
        }
    }

    /**
     * The player named at {@code index}, or the sender when there is no such argument.
     * Returns null (after telling the sender why) when it cannot be used.
     */
    protected Target target(CommandContext ctx, int index, boolean allowOffline) {
        if (argCount(ctx) <= index) {
            Player self = player(ctx);
            return self == null ? null : new Target(self, self);
        }
        String name = arg(ctx, index);
        CommandSender sender = ctx.getCommandSender();
        if (sender instanceof Player player && player.getName().equalsIgnoreCase(name)) {
            return new Target(player, player);
        }
        if (!permitted(ctx, StaffModule.OTHERS)) {
            return null;
        }
        OfflinePlayer found = Players.known(name).orElse(null);
        if (found == null) {
            msg(ctx, "general.invalid-player");
            return null;
        }
        Player online = found.getPlayer();
        if (online == null && !allowOffline) {
            msg(ctx, "staff.online-only");
            return null;
        }
        return new Target(found, online);
    }

    /** Sends the self / other / target message trio for an action. */
    protected void report(CommandContext ctx, Target target, String key, Object... placeholders) {
        Object[] withPlayer = with(placeholders, "player", target.name());
        if (target.isSelf(ctx.getCommandSender())) {
            msg(ctx, "staff." + key + "-self", withPlayer);
            return;
        }
        msg(ctx, "staff." + key + "-other", withPlayer);
        if (target.online() != null) {
            msg(target.online(), "staff." + key + "-target", withPlayer);
        } else {
            msg(ctx, "staff.offline-applied", "player", target.name());
        }
    }

    protected static Object[] with(Object[] placeholders, Object... extra) {
        Object[] out = new Object[placeholders.length + extra.length];
        System.arraycopy(placeholders, 0, out, 0, placeholders.length);
        System.arraycopy(extra, 0, out, placeholders.length, extra.length);
        return out;
    }

    protected List<String> playerCompletion(CommandContext ctx, int index) {
        if (argCount(ctx) == index + 1 && PermissionHelper.has(ctx.getCommandSender(), StaffModule.OTHERS)) {
            return onlineNames(arg(ctx, index));
        }
        return List.of();
    }
}
