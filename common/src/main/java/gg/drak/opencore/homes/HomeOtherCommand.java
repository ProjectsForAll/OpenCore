package gg.drak.opencore.homes;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.util.Players;
import host.plas.bou.commands.CommandContext;
import host.plas.bou.scheduling.TaskManager;
import java.util.List;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * {@code /homeother <player> <home>}: teleports to another player's home by number or name.
 * An offline player's homes are read from the database off the main thread.
 */
final class HomeOtherCommand extends OcCommand {
    private static final String PERMISSION = "opencore.commands.homeother.default";
    private final HomesModule homes = OpenCore.getInstance().getHomes();

    HomeOtherCommand() {
        super("homeother", "homes");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null || !permitted(ctx, PERMISSION)) {
            return;
        }
        if (argCount(ctx) < 2) {
            msg(player, "homes.usage-homeother");
            return;
        }
        OfflinePlayer target = known(ctx, arg(ctx, 0)).orElse(null);
        if (target == null) {
            return;
        }
        String query = joinFrom(ctx, 1);
        plugin.getDatabase().supply(() -> homes.find(target.getUniqueId(), query))
                .thenAccept(home -> TaskManager.runTask(player, () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    if (home == null) {
                        msg(player, "homes.not-exist-name", "name", query);
                        return;
                    }
                    homes.teleport(player, home);
                }));
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (!PermissionHelper.has(ctx.getCommandSender(), PERMISSION)) {
            return List.of();
        }
        if (argCount(ctx) == 1) {
            return onlineNames(arg(ctx, 0));
        }
        Player target = argCount(ctx) == 2 ? Players.exact(arg(ctx, 0)) : null;
        if (target == null) {
            return List.of();
        }
        return filter(homes.list(target.getUniqueId()).stream().map(HomesModule.Home::query).toList(), arg(ctx, 1));
    }
}
