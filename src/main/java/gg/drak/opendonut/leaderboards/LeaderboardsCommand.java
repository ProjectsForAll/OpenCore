package gg.drak.opendonut.leaderboards;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import java.util.Arrays;
import java.util.List;
import org.bukkit.entity.Player;

/** {@code /leaderboards (board)} — the leaderboard menus. */
final class LeaderboardsCommand extends OdCommand {
    private final LeaderboardsModule module;

    LeaderboardsCommand(DonutSMPCore plugin, LeaderboardsModule module) {
        super(plugin, "leaderboards", "leaderboards");
        this.module = module;
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        Board board = Board.byId(arg(ctx, 0));
        if (board != null) {
            LeaderboardMenus.openBoard(plugin, module, player, board);
        } else {
            LeaderboardMenus.openHub(plugin, module, player);
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return argCount(ctx) == 1 ? filter(Arrays.stream(Board.values()).map(Board::id).toList(), arg(ctx, 0)) : List.of();
    }
}
