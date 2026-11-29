package gg.drak.opencore.spawn;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.util.StoredLocation;
import host.plas.bou.commands.CommandContext;
import org.bukkit.entity.Player;

/** {@code /setmainspawn} — sets the main spawn to your position. */
final class SetMainSpawnCommand extends OcCommand {
    private final SpawnModule spawns = OpenCore.getInstance().getSpawns();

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
