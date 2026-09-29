package gg.drak.opendonut.spawn;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.selection.Cuboid;
import gg.drak.opendonut.selection.SelectionWand;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import java.util.Locale;
import org.bukkit.entity.Player;

/**
 * {@code /setspawn <location|wand|region|max|remove|list> (spawn-id) (amount)}:
 * <ul>
 *   <li>{@code location (id)} sets (or creates) a spawn at your position; id defaults to 1</li>
 *   <li>{@code wand} gives the selection wand</li>
 *   <li>{@code region <id>} makes the wand selection that spawn's area</li>
 *   <li>{@code max <id> <amount>} sets the capacity shown in the menu</li>
 *   <li>{@code remove <id>} deletes a spawn; {@code list} lists them</li>
 * </ul>
 */
final class SetSpawnCommand extends OdCommand {
    private final SpawnModule spawns;
    private final SelectionWand wand;

    SetSpawnCommand(DonutSMPCore plugin, SpawnModule spawns, SelectionWand wand) {
        super(plugin, "setspawn");
        this.spawns = spawns;
        this.wand = wand;
    }

    @Override
    protected void execute(CommandContext ctx) {
        String action = arg(ctx, 0).toLowerCase(Locale.ROOT);
        switch (action) {
            case "wand" -> {
                Player player = player(ctx);
                if (player != null) {
                    player.getInventory().addItem(wand.wand());
                    msg(player, "selection.wand-given");
                }
            }
            case "list" -> msg(ctx, "spawn.list", "spawns",
                    String.join(", ", spawns.spawns().stream().map(Spawn::id).toList()));
            case "location", "" -> {
                Player player = player(ctx);
                if (player != null) {
                    String id = argCount(ctx) >= 2 ? arg(ctx, 1) : "1";
                    spawns.setLocation(id, player.getLocation());
                    msg(player, "spawn.set", "id", id);
                }
            }
            case "region" -> {
                Player player = player(ctx);
                Spawn spawn = existing(ctx, arg(ctx, 1));
                if (player == null || spawn == null) {
                    return;
                }
                Cuboid selection = wand.selection(player);
                if (selection == null) {
                    msg(player, "selection.missing");
                    return;
                }
                spawns.setRegion(spawn, selection);
                msg(player, "spawn.region-set", "id", spawn.id(), "region", selection.describe());
            }
            case "max" -> {
                Spawn spawn = existing(ctx, arg(ctx, 1));
                if (spawn == null) {
                    return;
                }
                int max = ctx.getIntArg(2).orElse(-1);
                if (max < 1) {
                    msg(ctx, "spawn.usage");
                    return;
                }
                spawns.setMaxPlayers(spawn, max);
                msg(ctx, "spawn.max-set", "id", spawn.id(), "max", max);
            }
            case "remove" -> {
                Spawn spawn = existing(ctx, arg(ctx, 1));
                if (spawn != null) {
                    spawns.remove(spawn);
                    msg(ctx, "spawn.removed", "id", spawn.id());
                }
            }
            default -> msg(ctx, "spawn.usage");
        }
    }

    private Spawn existing(CommandContext ctx, String id) {
        Spawn spawn = spawns.spawn(id);
        if (spawn == null) {
            msg(ctx, "spawn.unknown", "id", id);
        }
        return spawn;
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            return filter(List.of("location", "wand", "region", "max", "remove", "list"), arg(ctx, 0));
        }
        if (argCount(ctx) == 2 && !arg(ctx, 0).equalsIgnoreCase("wand")) {
            return filter(spawns.spawns().stream().map(Spawn::id).toList(), arg(ctx, 1));
        }
        return List.of();
    }
}
