package gg.drak.opencore.leaderboards;

import gg.drak.opencore.command.OcCommand;
import host.plas.bou.commands.CommandContext;
import java.util.Arrays;
import java.util.List;
import org.bukkit.entity.Player;

/** {@code /leaderboards (board)} — the leaderboard menus. */
final class LeaderboardsCommand extends OcCommand {

    LeaderboardsCommand() {
        super("leaderboards", "leaderboards");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        Board board = plugin.getLeaderboards().board(arg(ctx, 0));
        if (board != null) {
            LeaderboardMenus.openBoard(player, board);
        } else {
            LeaderboardMenus.openHub(player);
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return argCount(ctx) == 1 ? filter(plugin.getLeaderboards().boards().stream().map(Board::id).toList(), arg(ctx, 0)) : List.of();
    }
}
