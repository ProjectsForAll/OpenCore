package gg.drak.opendonut.homes;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * {@code /homes (player)}: the sender's homes menu, or with {@code donuthomes.others} another
 * player's homes. Teleporting by name is {@code /home}; see {@link HomeCommand}.
 */
final class HomesCommand extends OdCommand {
    static final String OTHERS_PERMISSION = "donuthomes.others";

    private final HomesModule homes = OpenDonut.getInstance().getHomes();

    HomesCommand() {
        super("homes", "homes");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        if (argCount(ctx) == 0) {
            new HomesMenu(player).open();
            return;
        }
        if (argCount(ctx) > 1) {
            msg(player, "homes.usage-homes");
            return;
        }
        if (!permitted(ctx, OTHERS_PERMISSION)) {
            return;
        }
        OfflinePlayer target = known(ctx, arg(ctx, 0)).orElse(null);
        if (target == null) {
            return;
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            new HomesMenu(player).open();
            return;
        }
        String targetName = target.getName() == null ? arg(ctx, 0) : target.getName();
        plugin.getDatabase().supply(() -> homes.list(target.getUniqueId()))
                .thenAccept(list -> new OtherHomesMenu(player, targetName, list).open());
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) != 1 || !ctx.getCommandSender().hasPermission(OTHERS_PERMISSION)) {
            return List.of();
        }
        return onlineNames(arg(ctx, 0));
    }
}
