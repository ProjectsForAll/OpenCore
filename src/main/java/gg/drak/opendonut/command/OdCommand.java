package gg.drak.opendonut.command;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.util.Players;
import host.plas.bou.commands.CommandContext;
import host.plas.bou.commands.SimplifiedCommand;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.logging.Level;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Base class for every OpenDonut command.
 *
 * <p>BOU binds the executor in the constructor by looking the name up in
 * {@code plugin.yml}, so each subclass must be declared there and constructed exactly
 * once per plugin enable. The command answers with {@code general.command-disabled}
 * while its feature toggle is off, which lets {@code /serversettings} switch features
 * without re-registering anything.
 */
public abstract class OdCommand extends SimplifiedCommand {
    protected final DonutSMPCore plugin;
    private final String feature;

    protected OdCommand(DonutSMPCore plugin, String name) {
        this(plugin, name, null);
    }

    /**
     * @param feature a {@code features.<feature>-enabled} key gating the command, or null
     */
    protected OdCommand(DonutSMPCore plugin, String name, String feature) {
        super(name, plugin);
        this.plugin = plugin;
        this.feature = feature;
    }

    protected abstract void execute(CommandContext ctx);

    protected List<String> complete(CommandContext ctx) {
        return List.of();
    }

    @Override
    public final boolean command(CommandContext ctx) {
        if (feature != null && !plugin.conf().feature(feature)) {
            plugin.messages().send(ctx.getCommandSender(), "general.command-disabled");
            return true;
        }
        try {
            execute(ctx);
        } catch (Throwable throwable) {
            plugin.getLogger().log(Level.SEVERE, "Command /" + getCommandName() + " failed", throwable);
            plugin.messages().send(ctx.getCommandSender(), "general.error");
        }
        return true;
    }

    @Override
    public final ConcurrentSkipListSet<String> tabComplete(CommandContext ctx) {
        if (feature != null && !plugin.conf().feature(feature)) {
            return new ConcurrentSkipListSet<>();
        }
        try {
            return new ConcurrentSkipListSet<>(complete(ctx));
        } catch (Throwable throwable) {
            return new ConcurrentSkipListSet<>();
        }
    }

    // ---- helpers shared by subclasses -------------------------------------------------

    protected void msg(CommandSender to, String path, Object... placeholders) {
        plugin.messages().send(to, path, placeholders);
    }

    protected void msg(CommandContext ctx, String path, Object... placeholders) {
        plugin.messages().send(ctx.getCommandSender(), path, placeholders);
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
        if (ctx.getCommandSender().hasPermission(permission)) {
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
        String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
                out.add(option);
            }
        }
        return out;
    }

    protected static List<String> onlineNames(String prefix) {
        return Players.onlineNames(prefix);
    }
}
