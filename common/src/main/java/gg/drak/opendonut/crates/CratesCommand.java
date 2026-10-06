package gg.drak.opendonut.crates;

import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import org.bukkit.entity.Player;

/** {@code /crates} — opens the crate token shop. */
final class CratesCommand extends OdCommand {
    CratesCommand() {
        super("crates", "crates");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player != null) {
            new TokenShopMenu(player).open();
        }
    }
}
