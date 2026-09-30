package gg.drak.opendonut.crates;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import java.util.Arrays;
import java.util.List;
import org.bukkit.entity.Player;

/**
 * {@code /setcrate <vote|play|shard> <crate-name>} — the next block the player breaks or
 * clicks becomes that crate. A crate can be placed on any number of blocks.
 */
final class SetCrateCommand extends OdCommand {
    private final CratesModule crates = OpenDonut.getInstance().getCrates();

    SetCrateCommand() {
        super("setcrate");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        CrateType type = CrateType.byName(arg(ctx, 0));
        if (type == null || argCount(ctx) < 2) {
            msg(player, "crates.usage-set");
            return;
        }
        Crate crate = crates.crate(arg(ctx, 1));
        if (crate == null || crate.type() != type) {
            msg(player, "crates.unknown", "type", type.id(), "crate", arg(ctx, 1));
            return;
        }
        crates.select(player, crate.id());
        msg(player, "crates.select-block", "crate", crate.id());
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            return filter(Arrays.stream(CrateType.values()).map(CrateType::id).toList(), arg(ctx, 0));
        }
        if (argCount(ctx) == 2) {
            CrateType type = CrateType.byName(arg(ctx, 0));
            return filter(crates.crates().stream().filter(crate -> crate.type() == type).map(Crate::id).toList(), arg(ctx, 1));
        }
        return List.of();
    }
}
