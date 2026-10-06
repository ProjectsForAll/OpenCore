package gg.drak.opendonut.collections;

import gg.drak.opendonut.OpenDonutEssentials;
import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/** {@code /collections ((player)|open <collection>)} */
final class CollectionsCommand extends OdCommand {
    private static final String PERMISSION = "donutsmpcore.collections";
    private static final String OTHERS = "donutsmpcore.collections.others";

    CollectionsCommand() {
        super("collections", "collections");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player viewer = player(ctx);
        if (viewer == null || !permitted(ctx, PERMISSION)) {
            return;
        }
        CollectionsModule module = OpenDonutEssentials.get().getCollections();
        if (argCount(ctx) >= 1 && arg(ctx, 0).equalsIgnoreCase("open")) {
            CollectionDefinition definition = argCount(ctx) >= 2 ? CollectionCatalog.get(arg(ctx, 1).toLowerCase(Locale.ROOT)) : null;
            if (definition == null) {
                msg(viewer, "collections.unknown", "collection", argCount(ctx) >= 2 ? arg(ctx, 1) : "");
                return;
            }
            module.progress(viewer.getUniqueId(), viewer.getName())
                    .thenAccept(progress -> CollectionMenus.openDetail(viewer, progress, definition));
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
                .thenAccept(progress -> CollectionMenus.openMain(viewer, progress));
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            List<String> options = new ArrayList<>(List.of("open"));
            if (ctx.getCommandSender().hasPermission(OTHERS)) {
                options.addAll(onlineNames(arg(ctx, 0)));
            }
            return filter(options, arg(ctx, 0));
        }
        if (argCount(ctx) == 2 && arg(ctx, 0).equalsIgnoreCase("open")) {
            return filter(new ArrayList<>(CollectionCatalog.getDefinitions().keySet()), arg(ctx, 1));
        }
        return List.of();
    }
}
