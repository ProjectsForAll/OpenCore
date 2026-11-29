package gg.drak.opencore.pacifism;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.OpenCoreEssentials;
import gg.drak.opencore.command.OcCommand;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /togglepvp ((player) (-f))}: flips your own PVP, or another online player's with
 * {@code opencore.pacifism.toggle.others}. {@code -f} (or {@code force}) skips the combat
 * and cooldown checks and needs {@code opencore.pacifism.force}.
 */
final class TogglePvpCommand extends OcCommand {
    private final PacifismModule pacifism = OpenCoreEssentials.get().getPacifism();

    TogglePvpCommand() {
        super("togglepvp", "pacifism");
    }

    @Override
    protected void execute(CommandContext ctx) {
        CommandSender sender = ctx.getCommandSender();
        boolean force = false;
        List<String> names = new ArrayList<>();
        for (int i = 0; i < argCount(ctx); i++) {
            String arg = arg(ctx, i);
            if (arg.equalsIgnoreCase("-f") || arg.equalsIgnoreCase("force")) {
                force = true;
            } else if (!arg.isEmpty()) {
                names.add(arg);
            }
        }
        if (force && !permitted(ctx, PacifismModule.FORCE)) {
            return;
        }
        Player target;
        if (names.isEmpty()) {
            target = player(ctx);
        } else {
            if (!permitted(ctx, PacifismModule.TOGGLE_OTHERS)) {
                return;
            }
            target = online(ctx, names.get(0));
        }
        if (target == null) {
            return;
        }
        boolean self = sender.equals(target);
        switch (pacifism.toggle(target, force)) {
            case IN_COMBAT -> msg(ctx, "pacifism.in-combat", "seconds", plugin.getCombat().secondsLeft(target));
            case COOLDOWN -> msg(ctx, "pacifism.cooldown",
                    "seconds", Math.max(1, (pacifism.cooldownLeft(target.getUniqueId()) + 999) / 1000));
            case ENABLED -> {
                msg(ctx, self ? "pacifism.enabled" : "pacifism.enabled-other", "player", target.getName());
                if (!self) {
                    msg(target, "pacifism.enabled-by", "player", sender.getName());
                }
            }
            case DISABLED -> {
                msg(ctx, self ? "pacifism.disabled" : "pacifism.disabled-other", "player", target.getName());
                if (!self) {
                    msg(target, "pacifism.disabled-by", "player", sender.getName());
                }
            }
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        CommandSender sender = ctx.getCommandSender();
        List<String> options = new ArrayList<>();
        if (argCount(ctx) == 1 && PermissionHelper.has(sender, PacifismModule.TOGGLE_OTHERS)) {
            options.addAll(onlineNames(arg(ctx, 0)));
        }
        if (argCount(ctx) <= 2 && PermissionHelper.has(sender, PacifismModule.FORCE)) {
            options.addAll(filter(List.of("-f"), arg(ctx, argCount(ctx) - 1)));
        }
        return options;
    }
}
