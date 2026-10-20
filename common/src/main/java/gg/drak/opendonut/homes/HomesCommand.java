package gg.drak.opendonut.homes;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.util.Players;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * {@code /homes} (alias {@code /home}): the homes menu, or {@code /home <number|name>} to teleport.
 * With {@code donuthomes.others}, {@code /homes <player>} opens that player's homes; the sender's
 * own home names are matched first, so a home named like a player still teleports.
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
        String query = joinFrom(ctx, 0);
        HomesModule.Home home = homes.find(player.getUniqueId(), query);
        if (home != null) {
            homes.teleport(player, home);
            return;
        }
        OfflinePlayer target = argCount(ctx) == 1 && player.hasPermission(OTHERS_PERMISSION)
                ? Players.known(query).orElse(null) : null;
        if (target == null) {
            msg(player, "homes.not-exist-name", "name", query);
            return;
        }
        String targetName = target.getName() == null ? query : target.getName();
        plugin.getDatabase().supply(() -> homes.list(target.getUniqueId()))
                .thenAccept(list -> new OtherHomesMenu(player, targetName, list).open());
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) != 1 || !(ctx.getCommandSender() instanceof Player player)) {
            return List.of();
        }
        List<String> options = new ArrayList<>(homes.list(player.getUniqueId()).stream()
                .map(home -> home.name() == null ? String.valueOf(home.slot()) : home.name()).toList());
        if (player.hasPermission(OTHERS_PERMISSION)) {
            options.addAll(onlineNames(""));
        }
        return filter(options, arg(ctx, 0));
    }
}
