package gg.drak.opencore.spawn;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import host.plas.bou.commands.CommandContext;
import org.bukkit.entity.Player;

/** {@code /spawns} — opens the spawn menu. */
final class SpawnsCommand extends OcCommand {
    private final SpawnModule spawns = OpenCore.getInstance().getSpawns();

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
