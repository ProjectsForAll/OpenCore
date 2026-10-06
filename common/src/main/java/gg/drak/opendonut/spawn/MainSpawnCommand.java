package gg.drak.opendonut.spawn;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import org.bukkit.entity.Player;

/** {@code /mainspawn} — teleport to the main spawn. */
final class MainSpawnCommand extends OdCommand {
    private final SpawnModule spawns = OpenDonut.getInstance().getSpawns();

    MainSpawnCommand() {
        super("mainspawn", "spawn");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        if (spawns.getMainSpawn() == null) {
            msg(player, "spawn.main-not-set");
            return;
        }
        spawns.teleportToMainSpawn(player);
    }
}
