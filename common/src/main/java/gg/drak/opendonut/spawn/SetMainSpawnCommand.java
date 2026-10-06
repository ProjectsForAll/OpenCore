package gg.drak.opendonut.spawn;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.util.StoredLocation;
import host.plas.bou.commands.CommandContext;
import org.bukkit.entity.Player;

/** {@code /setmainspawn} — sets the main spawn to your position. */
final class SetMainSpawnCommand extends OdCommand {
    private final SpawnModule spawns = OpenDonut.getInstance().getSpawns();

    SetMainSpawnCommand() {
        super("setmainspawn");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player != null) {
            spawns.setMainSpawn(player.getLocation());
            msg(player, "spawn.main-set", "location", StoredLocation.describe(player.getLocation()));
        }
    }
}
