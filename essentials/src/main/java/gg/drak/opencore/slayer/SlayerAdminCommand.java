package gg.drak.opencore.slayer;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCoreEssentials;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.statsync.StatsSyncCommand;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.LongUnaryOperator;
import org.bukkit.OfflinePlayer;

/**
 * {@code /slayeradmin (sync <all|<player>>|set <player> <mob|all> <kills>|add <player> <mob|all> <kills>
 * |remove <player> <mob|all> <kills>|reset <player> (mob))}
 */
final class SlayerAdminCommand extends StatsSyncCommand {
    private static final List<String> EDITS = List.of("set", "add", "remove");

    SlayerAdminCommand() {
        super("slayeradmin", "slayer", SlayerModule.ADMIN, "slayer", "Slayer",
                target -> OpenCoreEssentials.get().getSlayer().sync(target),
                () -> OpenCoreEssentials.get().getSlayer().syncAll());
    }

    @Override
    protected void execute(CommandContext ctx) {
        String action = arg(ctx, 0).toLowerCase(Locale.ROOT);
        if (action.equals("sync")) {
            super.execute(ctx);
            return;
        }
        if (!permitted(ctx, SlayerModule.ADMIN)) {
            return;
        }
        if (action.equals("reset") && argCount(ctx) >= 2) {
            reset(ctx);
        } else if (EDITS.contains(action) && argCount(ctx) >= 4) {
            edit(ctx, action);
        } else {
            msg(ctx, "slayer.admin-usage");
        }
    }

    private void edit(CommandContext ctx, String action) {
        OfflinePlayer target = known(ctx, arg(ctx, 1)).orElse(null);
        if (target == null) {
            return;
        }
        Collection<SlayerDefinition> mobs = mobs(ctx, arg(ctx, 2));
        if (mobs == null) {
            return;
        }
        long value;
        try {
            value = Long.parseLong(arg(ctx, 3));
        } catch (NumberFormatException exception) {
            value = -1L;
        }
        if (value < 0) {
            msg(ctx, "slayer.admin-invalid-amount", "amount", arg(ctx, 3));
            return;
        }
        long amount = value;
        LongUnaryOperator change = switch (action) {
            case "set" -> kills -> amount;
            case "add" -> kills -> kills + amount;
            default -> kills -> kills - amount;
        };
        String name = target.getName() == null ? arg(ctx, 1) : target.getName();
        String mob = mobs.size() == 1 ? mobs.iterator().next().displayName() : Lang.text("menus.slayer.every-mob");
        OpenCoreEssentials.get().getSlayer().modify(target.getUniqueId(), target.getName(), mobs, change)
                .whenComplete((done, error) -> report(ctx, error, "slayer.admin-" + action,
                        "player", name, "mob", mob, "amount", amount));
    }

    private void reset(CommandContext ctx) {
        OfflinePlayer target = known(ctx, arg(ctx, 1)).orElse(null);
        if (target == null) {
            return;
        }
        SlayerDefinition mob = null;
        if (argCount(ctx) >= 3 && !arg(ctx, 2).equalsIgnoreCase("all")) {
            mob = SlayerCatalog.get(arg(ctx, 2));
            if (mob == null) {
                msg(ctx, "slayer.unknown", "mob", arg(ctx, 2));
                return;
            }
        }
        String name = target.getName() == null ? arg(ctx, 1) : target.getName();
        String label = mob == null ? Lang.text("menus.slayer.every-mob") : mob.displayName();
        OpenCoreEssentials.get().getSlayer().reset(target.getUniqueId(), mob)
                .whenComplete((done, error) -> report(ctx, error, "slayer.admin-reset", "player", name, "mob", label));
    }

    /** One mob by id, or every mob for {@code all}; null (after telling the sender) when unknown. */
    private Collection<SlayerDefinition> mobs(CommandContext ctx, String raw) {
        if (raw.equalsIgnoreCase("all")) {
            return SlayerCatalog.getDefinitions().values();
        }
        SlayerDefinition definition = SlayerCatalog.get(raw);
        if (definition == null) {
            msg(ctx, "slayer.unknown", "mob", raw);
            return null;
        }
        return List.of(definition);
    }

    private void report(CommandContext ctx, Throwable error, String path, Object... placeholders) {
        if (error != null) {
            plugin.logSevere("/slayeradmin failed", error);
            msg(ctx, "general.error");
        } else {
            msg(ctx, path, placeholders);
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (!PermissionHelper.has(ctx.getCommandSender(), SlayerModule.ADMIN)) {
            return List.of();
        }
        String action = arg(ctx, 0).toLowerCase(Locale.ROOT);
        if (argCount(ctx) == 1) {
            return filter(new ArrayList<>(List.of("sync", "set", "add", "remove", "reset")), arg(ctx, 0));
        }
        if (action.equals("sync")) {
            return super.complete(ctx);
        }
        if (argCount(ctx) == 2 && (EDITS.contains(action) || action.equals("reset"))) {
            return filter(onlineNames(arg(ctx, 1)), arg(ctx, 1));
        }
        if (argCount(ctx) == 3 && (EDITS.contains(action) || action.equals("reset"))) {
            List<String> options = new ArrayList<>(List.of("all"));
            options.addAll(SlayerCatalog.getDefinitions().keySet());
            return filter(options, arg(ctx, 2));
        }
        if (argCount(ctx) == 4 && EDITS.contains(action)) {
            return filter(List.of("1", "10", "100", "1000"), arg(ctx, 3));
        }
        return List.of();
    }
}
