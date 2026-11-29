package gg.drak.opencore.crates;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import host.plas.bou.commands.CommandContext;
import org.bukkit.entity.Player;

/** {@code /delcrate} — the next block the player breaks or clicks stops being a crate. */
final class DelCrateCommand extends OcCommand {
    private final CratesModule crates = OpenCore.getInstance().getCrates();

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
