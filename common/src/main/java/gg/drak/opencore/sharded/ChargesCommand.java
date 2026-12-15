package gg.drak.opencore.sharded;

import gg.drak.opencore.command.OcCommand;
import host.plas.bou.commands.CommandContext;
import org.bukkit.entity.Player;

/** {@code /charges} — opens the menu that recharges bore and woodchopper tools with shards. */
final class ChargesCommand extends OcCommand {
    ChargesCommand() {
        super("charges", "sharded-items");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player != null) {
            new ChargesMenu(player).open();
        }
    }
}
