package gg.drak.opencore.command;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.util.Completions;
import gg.drak.opencore.util.Players;
import host.plas.bou.commands.CommandContext;
import host.plas.bou.commands.SimplifiedCommand;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentSkipListSet;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;

/**
 * Base class for every OpenCore command.
 *
 * <p>BOU binds the executor in the constructor by looking the name up in
 * {@code plugin.yml}, so each subclass must be declared there and constructed exactly
 * once per plugin enable. The command answers with {@code general.command-disabled}
 * while its feature toggle is off, which lets {@code /serversettings} switch features
 * without re-registering anything.
 */
public abstract class OcCommand extends SimplifiedCommand {
    protected final OpenCore plugin = OpenCore.getInstance();
    private final String feature;

    protected OcCommand(String name) {
        this(name, null);
    }

    /**
     * @param feature the feature gating the command (see {@link gg.drak.opencore.config.CoreConfig#feature}), or null
     */
    protected OcCommand(String name, String feature) {
        super(name, OpenCore.getInstance());
        this.feature = feature;
    }

    protected abstract void execute(CommandContext ctx);

    protected List<String> complete(CommandContext ctx) {
        return List.of();
    }

    @Override
    public final boolean command(CommandContext ctx) {
        if (feature != null && !plugin.getConf().feature(feature)) {
            plugin.getMessages().send(ctx.getCommandSender(), "general.command-disabled");
            return true;
        }
        // Bukkit lets the sender through when any node in the command's permission list
        // grants it; this catches a former node name that denies it.
        String required = requiredPermission();
        if (required != null && !PermissionHelper.has(ctx.getCommandSender(), required)) {
            plugin.getMessages().send(ctx.getCommandSender(), "general.no-permission");
            return true;
        }
        try {
            execute(ctx);
        } catch (Throwable throwable) {
            plugin.logSevere("Command /" + getCommandName() + " failed", throwable);
            plugin.getMessages().send(ctx.getCommandSender(), "general.error");
        }
        return true;
    }

    @Override
    public final ConcurrentSkipListSet<String> tabComplete(CommandContext ctx) {
        if (feature != null && !plugin.getConf().feature(feature)) {
            return new ConcurrentSkipListSet<>();
        }
        try {
            return new ConcurrentSkipListSet<>(complete(ctx));
        } catch (Throwable throwable) {
            return new ConcurrentSkipListSet<>();
        }
    }

    /** The {@code opencore} node from this command's {@code plugin.yml} permission, or null when it has none. */
    private String requiredPermission() {
        PluginCommand command = plugin.getCommand(getCommandName());
        String permission = command == null ? null : command.getPermission();
        if (permission == null || permission.isBlank()) {
            return null;
        }
        return permission.split(";", 2)[0];
    }

    // ---- helpers shared by subclasses -------------------------------------------------

    protected void msg(CommandSender to, String path, Object... placeholders) {
        plugin.getMessages().send(to, path, placeholders);
    }

    protected void msg(CommandContext ctx, String path, Object... placeholders) {
        plugin.getMessages().send(ctx.getCommandSender(), path, placeholders);
    }

    /** The sending player, or null after telling a console sender it must be a player. */
    protected Player player(CommandContext ctx) {
        if (ctx.getCommandSender() instanceof Player player) {
            return player;
        }
        msg(ctx, "general.players-only");
        return null;
    }

    /** Checks a permission, telling the sender when it is missing. */
    protected boolean permitted(CommandContext ctx, String permission) {
        if (PermissionHelper.has(ctx.getCommandSender(), permission)) {
            return true;
        }
        msg(ctx, "general.no-permission");
        return false;
    }

    protected static String arg(CommandContext ctx, int index) {
        return ctx.getStringArg(index);
    }

    protected static int argCount(CommandContext ctx) {
        return ctx.getArgCount();
    }

    /** Everything from {@code index} onward joined with spaces. */
    protected static String joinFrom(CommandContext ctx, int index) {
        return ctx.concatFrom(index);
    }

    /** An online player matched by exact name, telling the sender when there is none. */
    protected Player online(CommandContext ctx, String name) {
        Player target = Players.exact(name);
        if (target == null) {
            msg(ctx, "general.invalid-player");
        }
        return target;
    }

    /** A player who has joined before, matched by name, telling the sender when there is none. */
    protected Optional<OfflinePlayer> known(CommandContext ctx, String name) {
        Optional<OfflinePlayer> target = Players.known(name);
        if (target.isEmpty()) {
            msg(ctx, "general.invalid-player");
        }
        return target;
    }

    protected static List<String> filter(List<String> options, String prefix) {
        return Completions.filter(options, prefix);
    }

    protected static List<String> onlineNames(String prefix) {
        return Players.onlineNames(prefix);
    }
}
