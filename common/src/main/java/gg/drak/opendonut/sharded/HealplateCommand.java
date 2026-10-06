package gg.drak.opendonut.sharded;

import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import org.bukkit.entity.Player;

/** {@code /healplate} — opens the menu that recharges worn healplate armor with shards. */
final class HealplateCommand extends OdCommand {
    HealplateCommand() {
        super("healplate", "sharded-items");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player != null) {
            new HealplateMenu(player).open();
        }
    }
}
