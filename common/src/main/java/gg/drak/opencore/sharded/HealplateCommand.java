package gg.drak.opencore.sharded;

import gg.drak.opencore.command.OcCommand;
import host.plas.bou.commands.CommandContext;
import org.bukkit.entity.Player;

/** {@code /healplate} — opens the menu that recharges worn healplate armor with shards. */
final class HealplateCommand extends OcCommand {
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
