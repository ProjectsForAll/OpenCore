package gg.drak.opencore.spawn;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import host.plas.bou.commands.CommandContext;
import org.bukkit.entity.Player;

/** {@code /mainspawn} — teleport to the main spawn. */
final class MainSpawnCommand extends OcCommand {
    private final SpawnModule spawns = OpenCore.getInstance().getSpawns();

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
