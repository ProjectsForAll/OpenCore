package gg.drak.opendonut.homes;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import org.bukkit.entity.Player;

/** {@code /delhome <number|name>} */
final class DelHomeCommand extends OdCommand {
    private final HomesModule homes;

    DelHomeCommand(DonutSMPCore plugin, HomesModule homes) {
        super(plugin, "delhome", "homes");
        this.homes = homes;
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
