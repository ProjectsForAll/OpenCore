package gg.drak.opendonut.homes;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import org.bukkit.entity.Player;

/** {@code /home <home>}: teleports to one of the sender's homes by number or name. */
final class HomeCommand extends OdCommand {
    private final HomesModule homes = OpenDonut.getInstance().getHomes();

    HomeCommand() {
        super("home", "homes");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        if (argCount(ctx) == 0) {
            msg(player, "homes.usage-home");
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
        return filter(homes.list(player.getUniqueId()).stream().map(HomesModule.Home::query).toList(), arg(ctx, 0));
    }
}
