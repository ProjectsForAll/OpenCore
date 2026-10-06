package gg.drak.opendonut.crates;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import org.bukkit.entity.Player;

/** {@code /delcrate} — the next block the player breaks or clicks stops being a crate. */
final class DelCrateCommand extends OdCommand {
    private final CratesModule crates = OpenDonut.getInstance().getCrates();

    DelCrateCommand() {
        super("delcrate");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player != null) {
            crates.select(player, null);
            msg(player, "crates.select-delete");
        }
    }
}
