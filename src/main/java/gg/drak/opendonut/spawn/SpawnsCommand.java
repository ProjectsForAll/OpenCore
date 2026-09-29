package gg.drak.opendonut.spawn;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import org.bukkit.entity.Player;

/** {@code /spawns} — opens the spawn menu. */
final class SpawnsCommand extends OdCommand {
    private final SpawnModule spawns = OpenDonut.getInstance().getSpawns();

    SpawnsCommand() {
        super("spawns", "spawn");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        if (spawns.spawns().isEmpty()) {
            msg(player, "spawn.no-spawns");
            return;
        }
        new SpawnMenu(player).open();
    }
}
