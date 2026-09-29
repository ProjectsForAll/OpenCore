package gg.drak.opendonut.staff;

import gg.drak.opendonut.DonutSMPCore;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

/**
 * {@code /jump} (onto the block you look at), {@code /top} (highest block in the column),
 * {@code /down} and {@code /upper} (the next floor below or above: a solid block with
 * two free blocks over it, at least two blocks from the previous floor).
 */
final class LayerCommands extends StaffCommand {
    enum Kind { JUMP, TOP, DOWN, UPPER }

    private final Kind kind;

    LayerCommands(DonutSMPCore plugin, StaffModule staff, String name, Kind kind) {
        super(plugin, staff, name);
        this.kind = kind;
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        Optional<Location> destination = switch (kind) {
            case JUMP -> jump(player);
            case TOP -> top(player);
            case DOWN -> down(player);
            case UPPER -> upper(player);
        };
        if (destination.isEmpty()) {
            msg(player, kind == Kind.JUMP ? "staff.jump-no-block" : "staff.layer-none");
            return;
        }
        player.teleportAsync(destination.get());
        msg(player, kind == Kind.JUMP ? "staff.jump-success" : "staff.layer-success");
    }

    private static Optional<Location> jump(Player player) {
        Block target = player.getTargetBlockExact(120);
        if (target == null) {
            return Optional.empty();
        }
        int x = target.getX();
        int z = target.getZ();
        World world = target.getWorld();
        for (int y = target.getY(); y < world.getMaxHeight() - 1; y++) {
            if (world.getBlockAt(x, y + 1, z).isPassable() && world.getBlockAt(x, y + 2, z).isPassable()) {
                return Optional.of(stand(player, x, y + 1, z));
            }
        }
        return Optional.empty();
    }

    private static Optional<Location> top(Player player) {
        World world = player.getWorld();
        int x = player.getLocation().getBlockX();
        int z = player.getLocation().getBlockZ();
        for (int y = world.getMaxHeight() - 1; y >= world.getMinHeight(); y--) {
            if (!world.getBlockAt(x, y, z).getType().isAir()) {
                return Optional.of(stand(player, x, y + 1, z));
            }
        }
        return Optional.empty();
    }

    private static Optional<Location> down(Player player) {
        List<Integer> floors = floors(player.getWorld(), player.getLocation().getBlockX(), player.getLocation().getBlockZ());
        int feet = player.getLocation().getBlockY();
        for (int i = floors.size() - 1; i >= 0; i--) {
            if (floors.get(i) < feet - 1) {
                return Optional.of(stand(player, player.getLocation().getBlockX(), floors.get(i) + 1, player.getLocation().getBlockZ()));
            }
        }
        return Optional.empty();
    }

    private static Optional<Location> upper(Player player) {
        List<Integer> floors = floors(player.getWorld(), player.getLocation().getBlockX(), player.getLocation().getBlockZ());
        int feet = player.getLocation().getBlockY();
        for (int floor : floors) {
            if (floor >= feet) {
                return Optional.of(stand(player, player.getLocation().getBlockX(), floor + 1, player.getLocation().getBlockZ()));
            }
        }
        return top(player).filter(location -> location.getBlockY() > feet);
    }

    /** Standable floors in the column, lowest first; floors closer than two air blocks merge. */
    private static List<Integer> floors(World world, int x, int z) {
        List<Integer> floors = new ArrayList<>();
        Integer last = null;
        for (int y = world.getMinHeight(); y < world.getMaxHeight() - 2; y++) {
            if (world.getBlockAt(x, y, z).getType().isAir()
                    || !world.getBlockAt(x, y + 1, z).getType().isAir()
                    || !world.getBlockAt(x, y + 2, z).getType().isAir()) {
                continue;
            }
            if (last != null && y - last - 1 < 2) {
                floors.set(floors.size() - 1, y);
            } else {
                floors.add(y);
            }
            last = y;
        }
        return floors;
    }

    private static Location stand(Player player, int x, int y, int z) {
        Location current = player.getLocation();
        return new Location(current.getWorld(), x + 0.5, y, z + 0.5, current.getYaw(), current.getPitch());
    }
}
