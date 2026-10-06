package gg.drak.opendonut.progression;

import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.entity.Player;

/** {@code /progressionleaderboard (stars|total|<category>)} — the progression boards. */
final class ProgressionBoardCommand extends OdCommand {
    ProgressionBoardCommand() {
        super("progressionleaderboard", "progression");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        String choice = arg(ctx, 0).toLowerCase(Locale.ROOT);
        switch (choice) {
            case "" -> ProgressionMenus.openHub(player);
            case "stars" -> ProgressionMenus.openBoard(player, null, true);
            case "total", "exp", "total-exp" -> ProgressionMenus.openBoard(player, null, false);
            default -> {
                ProgressionStat stat = ProgressionStat.byKey(choice);
                if (stat == null) {
                    msg(player, "progression.unknown-category", "category", arg(ctx, 0));
                    return;
                }
                ProgressionMenus.openBoard(player, stat, false);
            }
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) != 1) {
            return List.of();
        }
        List<String> options = new ArrayList<>(List.of("stars", "total"));
        for (ProgressionStat stat : ProgressionStat.values()) {
            options.add(stat.key());
        }
        return filter(options, arg(ctx, 0));
    }
}
