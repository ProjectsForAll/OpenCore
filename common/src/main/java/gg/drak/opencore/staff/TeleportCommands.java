package gg.drak.opencore.staff;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.util.StoredLocation;
import host.plas.bou.commands.CommandContext;
import host.plas.bou.scheduling.TaskManager;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import lombok.experimental.UtilityClass;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Staff teleports. An offline player is found where they logged out (or where staff
 * last queued them); moving an offline player queues the teleport for their next join.
 * {@code /tpo}, {@code /tpohere} and {@code /tpopos} are aliases kept for muscle memory.
 */
@UtilityClass
class TeleportCommands {
    /** Where a player is: their live location, or (read off-thread) their stored one. */
    static void locate(OfflinePlayer player, Consumer<Location> callback) {
        OpenCore plugin = OpenCore.getInstance();
        Player online = player.getPlayer();
        if (online != null) {
            callback.accept(online.getLocation());
            return;
        }
        plugin.getDatabase().supply(() -> plugin.getLocations().offlineLocation(player.getUniqueId()))
                .thenAccept(stored -> TaskManager.runTask(() -> callback.accept(stored == null ? null : stored.toLocation())));
    }

    /** Moves {@code mover} to {@code destination}, now if online or at their next join. */
    static void move(OfflinePlayer mover, Location destination) {
        OpenCore plugin = OpenCore.getInstance();
        Player online = mover.getPlayer();
        if (online != null) {
            Compat.teleportAsync(online, destination);
        } else {
            plugin.getLocations().queueTeleport(mover.getUniqueId(), destination);
        }
    }

    static boolean isCoord(String token) {
        if (token == null || token.isEmpty()) {
            return false;
        }
        String number = token.startsWith("~") ? token.substring(1) : token;
        if (number.isEmpty()) {
            return true;
        }
        try {
            return Double.isFinite(Double.parseDouble(number));
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    /** {@code x y z (yaw) (pitch)} against {@code base}; {@code ~} values are relative. Null when invalid. */
    static Location parse(String[] args, Location base) {
        if (args.length < 3 || args.length > 5 || base == null) {
            return null;
        }
        Double x = coord(args[0], base.getX());
        Double y = coord(args[1], base.getY());
        Double z = coord(args[2], base.getZ());
        Double yaw = args.length > 3 ? coord(args[3], base.getYaw()) : Double.valueOf(base.getYaw());
        Double pitch = args.length > 4 ? coord(args[4], base.getPitch()) : Double.valueOf(base.getPitch());
        if (x == null || y == null || z == null || yaw == null || pitch == null) {
            return null;
        }
        // Whole-number coordinates mean the block, so stand in its centre.
        double cx = args[0].contains(".") || args[0].startsWith("~") ? x : x + 0.5;
        double cz = args[2].contains(".") || args[2].startsWith("~") ? z : z + 0.5;
        return new Location(base.getWorld(), cx, y, cz, yaw.floatValue(), pitch.floatValue());
    }

    private static Double coord(String token, double relativeTo) {
        try {
            if (token.startsWith("~")) {
                return token.length() == 1 ? relativeTo : relativeTo + Double.parseDouble(token.substring(1));
            }
            double value = Double.parseDouble(token);
            return Double.isFinite(value) ? value : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /** {@code /tp <target> (player)}, {@code /tp <x> <y> <z> (yaw) (pitch)}; also {@code /tpo}. */
    static final class Tp extends StaffCommand {
        Tp(String name) {
            super(name);
        }

        @Override
        protected void execute(CommandContext ctx) {
            if (argCount(ctx) >= 3 && isCoord(arg(ctx, 0))) {
                Positions.run(this, ctx);
                return;
            }
            if (argCount(ctx) < 1) {
                msg(ctx, "staff.tp-usage");
                return;
            }
            OfflinePlayer destination = known(ctx, arg(ctx, 0)).orElse(null);
            if (destination == null) {
                return;
            }
            OfflinePlayer mover;
            if (argCount(ctx) >= 2) {
                if (!permitted(ctx, StaffModule.OTHERS)) {
                    return;
                }
                mover = known(ctx, arg(ctx, 1)).orElse(null);
            } else {
                mover = player(ctx);
            }
            if (mover == null) {
                return;
            }
            CommandSender sender = ctx.getCommandSender();
            OfflinePlayer finalMover = mover;
            locate(destination, location -> {
                if (location == null) {
                    msg(sender, "staff.offline-location-unavailable");
                    return;
                }
                move(finalMover, location);
                Target target = new Target(finalMover, finalMover.getPlayer());
                if (target.isSelf(sender)) {
                    msg(sender, "staff.tp-self", "player", destination.getName());
                } else {
                    msg(sender, "staff.tp-other", "player", target.name(), "target", destination.getName());
                    if (target.online() != null) {
                        msg(target.online(), "staff.tp-target", "target", destination.getName());
                    } else {
                        msg(sender, "staff.offline-applied", "player", target.name());
                    }
                }
            });
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) == 1 || (argCount(ctx) == 2 && !isCoord(arg(ctx, 0))
                    && PermissionHelper.has(ctx.getCommandSender(), StaffModule.OTHERS))) {
                return onlineNames(arg(ctx, argCount(ctx) - 1));
            }
            return List.of();
        }
    }

    /** {@code /tphere <player>}; also {@code /tpohere}. */
    static final class TpHere extends StaffCommand {
        TpHere(String name) {
            super(name);
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player self = player(ctx);
            if (self == null) {
                return;
            }
            if (argCount(ctx) < 1) {
                msg(ctx, "staff.tphere-usage");
                return;
            }
            OfflinePlayer target = known(ctx, arg(ctx, 0)).orElse(null);
            if (target == null) {
                return;
            }
            move(target, self.getLocation());
            msg(self, "staff.tphere-staff", "player", target.getName());
            Player online = target.getPlayer();
            if (online != null) {
                msg(online, "staff.tphere-target");
            } else {
                msg(self, "staff.offline-applied", "player", target.getName());
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
        }
    }

    /** {@code /tppos (player) <x> <y> <z> (yaw) (pitch)}; also {@code /tpopos}. */
    static final class TpPos extends StaffCommand {
        TpPos(String name) {
            super(name);
        }

        @Override
        protected void execute(CommandContext ctx) {
            Positions.run(this, ctx);
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) == 1 && !isCoord(arg(ctx, 0)) && PermissionHelper.has(ctx.getCommandSender(), StaffModule.OTHERS)) {
                return onlineNames(arg(ctx, 0));
            }
            return List.of("~");
        }
    }

    /** The shared {@code (player) <x> <y> <z> (yaw) (pitch)} flow. */
    @UtilityClass
    private class Positions {
        static void run(StaffCommand command, CommandContext ctx) {
            OpenCore plugin = OpenCore.getInstance();
            String[] args = ctx.getArgsAsStringArray();
            CommandSender sender = ctx.getCommandSender();
            OfflinePlayer mover;
            String[] coords;
            if (args.length >= 1 && !isCoord(args[0])) {
                if (!PermissionHelper.has(sender, StaffModule.OTHERS)) {
                    plugin.getMessages().send(sender, "general.no-permission");
                    return;
                }
                mover = gg.drak.opencore.util.Players.known(args[0]).orElse(null);
                if (mover == null) {
                    plugin.getMessages().send(sender, "general.invalid-player");
                    return;
                }
                coords = Arrays.copyOfRange(args, 1, args.length);
            } else if (sender instanceof Player player) {
                mover = player;
                coords = args;
            } else {
                plugin.getMessages().send(sender, "staff.tppos-usage");
                return;
            }
            if (coords.length < 3) {
                plugin.getMessages().send(sender, "staff.tppos-usage");
                return;
            }
            locate(mover, base -> {
                Location fallbackBase = base;
                if (fallbackBase == null && sender instanceof Player player) {
                    fallbackBase = player.getLocation();
                }
                Location destination = parse(coords, fallbackBase);
                World world = destination == null ? null : destination.getWorld();
                if (world == null) {
                    plugin.getMessages().send(sender, "staff.tppos-invalid");
                    return;
                }
                move(mover, destination);
                String text = StoredLocation.describe(destination);
                StaffCommand.Target target = new StaffCommand.Target(mover, mover.getPlayer());
                if (target.isSelf(sender)) {
                    plugin.getMessages().send(sender, "staff.tppos-self", "coords", text);
                } else {
                    plugin.getMessages().send(sender, "staff.tppos-other", "player", target.name(), "coords", text);
                    if (target.online() != null) {
                        plugin.getMessages().send(target.online(), "staff.tppos-target", "coords", text);
                    } else {
                        plugin.getMessages().send(sender, "staff.offline-applied", "player", target.name());
                    }
                }
            });
        }
    }
}
