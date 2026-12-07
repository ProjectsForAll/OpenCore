package gg.drak.opencore.slayer;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCoreEssentials;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.config.Lang;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/** {@code /slayer ((player)|open <mob>|collect <<category>|all>)}; {@code claim} is an alias of {@code collect}. */
final class SlayerCommand extends OcCommand {
    private static final String PERMISSION = "opencore.commands.slayer.default";
    private static final String OTHERS = "opencore.commands.slayer.others";

    SlayerCommand() {
        super("slayer", "slayer");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player viewer = player(ctx);
        if (viewer == null || !permitted(ctx, PERMISSION)) {
            return;
        }
        SlayerModule module = OpenCoreEssentials.get().getSlayer();
        if (argCount(ctx) >= 1 && arg(ctx, 0).equalsIgnoreCase("open")) {
            SlayerDefinition definition = argCount(ctx) >= 2 ? SlayerCatalog.get(arg(ctx, 1)) : null;
            if (definition == null) {
                msg(viewer, "slayer.unknown", "mob", argCount(ctx) >= 2 ? arg(ctx, 1) : "");
                return;
            }
            module.progress(viewer.getUniqueId(), viewer.getName())
                    .thenAccept(progress -> SlayerMenus.openDetail(viewer, progress, definition));
            return;
        }
        if (argCount(ctx) >= 1 && (arg(ctx, 0).equalsIgnoreCase("collect") || arg(ctx, 0).equalsIgnoreCase("claim"))) {
            collect(ctx, viewer, module);
            return;
        }
        OfflinePlayer target = viewer;
        if (argCount(ctx) >= 1 && !arg(ctx, 0).equalsIgnoreCase(viewer.getName())) {
            if (!permitted(ctx, OTHERS)) {
                return;
            }
            target = known(ctx, arg(ctx, 0)).orElse(null);
            if (target == null) {
                return;
            }
        }
        module.progress(target.getUniqueId(), target.getName())
                .thenAccept(progress -> SlayerMenus.openMain(viewer, progress));
    }

    /** {@code collect <<category>|all>}: claims every completed level in a category, or in every track. */
    private void collect(CommandContext ctx, Player viewer, SlayerModule module) {
        if (argCount(ctx) < 2) {
            msg(viewer, "slayer.collect-usage");
            return;
        }
        String name = arg(ctx, 1);
        Collection<SlayerDefinition> definitions;
        String target;
        if (name.equalsIgnoreCase("all")) {
            definitions = SlayerCatalog.getDefinitions().values();
            target = Lang.text("slayer.collect-all-target");
        } else {
            SlayerCategory category = SlayerCategory.byName(name);
            if (category == null || !SlayerCatalog.categories().contains(category)) {
                msg(viewer, "slayer.unknown-category", "category", name);
                return;
            }
            definitions = SlayerCatalog.in(category);
            target = category.getDisplayName();
        }
        SlayerModule.Collected collected = module.collect(viewer, definitions);
        switch (collected.result()) {
            case DISABLED -> msg(viewer, "slayer.rewards-disabled");
            case KARMA_OFF -> msg(viewer, "slayer.karma-unavailable");
            case LOCKED -> msg(viewer, "general.error");
            default -> {
                if (collected.count() == 0) {
                    msg(viewer, "slayer.nothing-to-collect", "target", target);
                } else {
                    msg(viewer, "slayer.collected", "count", collected.count(), "target", target,
                            "karma", collected.karma());
                }
            }
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            List<String> options = new ArrayList<>(List.of("open", "collect"));
            if (PermissionHelper.has(ctx.getCommandSender(), OTHERS)) {
                options.addAll(onlineNames(arg(ctx, 0)));
            }
            return filter(options, arg(ctx, 0));
        }
        if (argCount(ctx) == 2 && arg(ctx, 0).equalsIgnoreCase("open")) {
            return filter(new ArrayList<>(SlayerCatalog.getDefinitions().keySet()), arg(ctx, 1));
        }
        if (argCount(ctx) == 2 && (arg(ctx, 0).equalsIgnoreCase("collect") || arg(ctx, 0).equalsIgnoreCase("claim"))) {
            List<String> options = new ArrayList<>(List.of("all"));
            SlayerCatalog.categories().forEach(category -> options.add(category.id()));
            return filter(options, arg(ctx, 1));
        }
        return List.of();
    }
}
