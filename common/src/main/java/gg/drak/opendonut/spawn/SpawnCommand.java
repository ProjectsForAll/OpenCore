package gg.drak.opendonut.spawn;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import org.bukkit.entity.Player;

/**
 * {@code /spawn (spawn-id)} — teleport to the main spawn, or to a numbered spawn by id.
 * Without a main spawn set, the bare command opens the spawn menu instead. With only the main
 * spawn, it always goes there.
 */
final class SpawnCommand extends OdCommand {
    private final SpawnModule spawns = OpenDonut.getInstance().getSpawns();

    SpawnCommand() {
        super("spawn", "spawn");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        if (!spawns.isMultiSpawn()) {
            if (spawns.getMainSpawn() == null) {
                msg(player, "spawn.no-spawns");
                return;
            }
            spawns.teleportToMainSpawn(player);
            return;
        }
        if (argCount(ctx) >= 1) {
            Spawn spawn = spawns.spawn(arg(ctx, 0));
            if (spawn == null) {
                msg(player, "spawn.unknown", "id", arg(ctx, 0));
                return;
            }
            spawns.teleport(player, spawn);
            return;
        }
        if (spawns.getMainSpawn() != null) {
            spawns.teleportToMainSpawn(player);
            return;
        }
        if (spawns.spawns().isEmpty()) {
            msg(player, "spawn.no-spawns");
            return;
        }
        new SpawnMenu(player).open();
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return argCount(ctx) == 1 && spawns.isMultiSpawn() ? filter(spawns.spawns().stream().map(Spawn::getId).toList(), arg(ctx, 0)) : List.of();
    }
}
