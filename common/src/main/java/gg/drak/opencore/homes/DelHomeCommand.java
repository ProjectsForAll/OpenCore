package gg.drak.opencore.homes;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import org.bukkit.entity.Player;

/** {@code /delhome <number|name>} */
final class DelHomeCommand extends OcCommand {
    private final HomesModule homes = OpenCore.getInstance().getHomes();

    DelHomeCommand() {
        super("delhome", "homes");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        if (argCount(ctx) == 0) {
            msg(player, "homes.usage-delhome");
            return;
        }
        HomesModule.Home home = homes.find(player.getUniqueId(), joinFrom(ctx, 0));
        if (home == null) {
            msg(player, "homes.not-exist-name", "name", joinFrom(ctx, 0));
            return;
        }
        homes.delete(player.getUniqueId(), home.slot());
        msg(player, "homes.deleted", "home", home.label());
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) != 1 || !(ctx.getCommandSender() instanceof Player player)) {
            return List.of();
        }
        return filter(homes.list(player.getUniqueId()).stream()
                .map(home -> home.name() == null ? String.valueOf(home.slot()) : home.name()).toList(), arg(ctx, 0));
    }
}
