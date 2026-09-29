package gg.drak.opendonut.homes;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import org.bukkit.entity.Player;

/** {@code /homes} (alias {@code /home}): the homes menu, or {@code /home <number|name>} to teleport. */
final class HomesCommand extends OdCommand {
    private final HomesModule homes;

    HomesCommand(DonutSMPCore plugin, HomesModule homes) {
        super(plugin, "homes", "homes");
        this.homes = homes;
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        if (argCount(ctx) == 0) {
            new HomesMenu(plugin, homes, player).open();
            return;
        }
        String query = joinFrom(ctx, 0);
        HomesModule.Home home = homes.find(player.getUniqueId(), query);
        if (home == null) {
            msg(player, "homes.not-exist-name", "name", query);
            return;
        }
        homes.teleport(player, home);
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
