package gg.drak.opencore.back;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.locations.LocationService;
import gg.drak.opencore.util.StoredLocation;
import host.plas.bou.commands.CommandContext;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /back (<player> (target)|<n> <player> (target))} and
 * {@code /dback (<player> (target))}.
 *
 * <p>{@code player} is whose location is used, {@code target} is who is moved there
 * (default: the sender), and {@code n} picks how far back to go (1 is the newest).
 * A plain {@code /dback} uses up the death location. Every teleport, this one included,
 * records the spot left behind, so a plain {@code /back} twice returns you.
 */
public final class BackCommand extends OcCommand {
    private static final String OTHERS = "opencore.commands.back.others";
    private static final String TELEPORT_OTHERS = "opencore.commands.back.others.teleport";

    private final LocationService locations = OpenCore.getInstance().getLocations();
    private final boolean death;

    public BackCommand(boolean death) {
        super(death ? "dback" : "back", "back");
        this.death = death;
    }

    @Override
    protected void execute(CommandContext ctx) {
        CommandSender sender = ctx.getCommandSender();
        int index = 0;
        int depth = 1;
        if (!death && argCount(ctx) > 0) {
            int parsed = parseDepth(arg(ctx, 0));
            if (parsed > 0) {
                depth = Math.min(parsed, locations.historySize());
                index = 1;
            }
        }
        int remaining = argCount(ctx) - index;
        if (remaining > 2) {
            msg(ctx, death ? "back.usage-dback" : "back.usage");
            return;
        }
        String sourceName = remaining >= 1 ? arg(ctx, index) : null;
        String targetName = remaining == 2 ? arg(ctx, index + 1) : null;

        OfflinePlayer source = resolve(ctx, sourceName, OTHERS);
        if (source == null) {
            return;
        }
        OfflinePlayer target;
        if (targetName == null) {
            Player self = player(ctx);
            if (self == null) {
                return;
            }
            target = self;
        } else {
            target = resolve(ctx, targetName, TELEPORT_OTHERS);
            if (target == null) {
                return;
            }
        }
        boolean plain = sourceName == null && targetName == null;
        int chosenDepth = depth;
        UUID sourceId = source.getUniqueId();
        plugin.getDatabase().supply(() -> {
            if (death) {
                return locations.death(sourceId);
            }
            List<StoredLocation> history = locations.history(sourceId);
            return chosenDepth <= history.size() ? history.get(chosenDepth - 1) : null;
        }).thenAccept(stored -> TaskManager.runTask(() -> finish(sender, source, target, stored, plain)));
    }

    private void finish(CommandSender sender, OfflinePlayer source, OfflinePlayer target, StoredLocation stored, boolean plain) {
        if (stored == null) {
            msg(sender, death ? "back.no-death-location" : "back.no-location");
            return;
        }
        Location location = stored.toLocation();
        if (location == null) {
            msg(sender, "back.world-unavailable");
            return;
        }
        Player online = target.getPlayer();
        if (online == null) {
            locations.queueTeleport(target.getUniqueId(), location);
            msg(sender, "staff.offline-applied", "player", target.getName());
            return;
        }
        // The teleport listener records where the player left from, so /back twice returns them.
        if (plain) {
            plugin.getTeleports().teleport(online, () -> location, success -> {
                if (success) {
                    if (death) {
                        locations.clearDeath(source.getUniqueId());
                    }
                    msg(online, death ? "back.teleported-death" : "back.teleported");
                }
            });
            return;
        }
        plugin.getTeleports().teleportNow(online, location, success -> {
            if (!success) {
                return;
            }
            msg(online, "back.teleported-to-other", "player", source.getName());
            if (!sender.equals(online)) {
                msg(sender, "back.teleported-other", "player", source.getName(), "target", online.getName());
            }
        });
    }

    private OfflinePlayer resolve(CommandContext ctx, String name, String permission) {
        if (name == null) {
            return player(ctx);
        }
        boolean self = ctx.getCommandSender() instanceof Player player && player.getName().equalsIgnoreCase(name);
        if (!self && !permitted(ctx, permission)) {
            return null;
        }
        return known(ctx, name).orElse(null);
    }

    private static int parseDepth(String text) {
        try {
            int value = Integer.parseInt(text);
            return value >= 1 ? value : -1;
        } catch (NumberFormatException exception) {
            return -1;
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        CommandSender sender = ctx.getCommandSender();
        boolean others = PermissionHelper.has(sender, OTHERS) || PermissionHelper.has(sender, TELEPORT_OTHERS);
        List<String> out = new ArrayList<>();
        if (!death && argCount(ctx) == 1) {
            for (int i = 1; i <= locations.historySize(); i++) {
                out.add(String.valueOf(i));
            }
        }
        if (others) {
            boolean depthLed = !death && argCount(ctx) > 1 && parseDepth(arg(ctx, 0)) > 0;
            int nameIndex = argCount(ctx) - 1 - (depthLed ? 1 : 0);
            if (nameIndex == 0 || nameIndex == 1) {
                out.addAll(onlineNames(""));
            }
        }
        return filter(out, arg(ctx, argCount(ctx) - 1));
    }
}
