package gg.drak.opencore.slayer;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCoreEssentials;
import gg.drak.opencore.command.OcCommand;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/** {@code /slayer ((player)|open <mob>)} */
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

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            List<String> options = new ArrayList<>(List.of("open"));
            if (PermissionHelper.has(ctx.getCommandSender(), OTHERS)) {
                options.addAll(onlineNames(arg(ctx, 0)));
            }
            return filter(options, arg(ctx, 0));
        }
        if (argCount(ctx) == 2 && arg(ctx, 0).equalsIgnoreCase("open")) {
            return filter(new ArrayList<>(SlayerCatalog.getDefinitions().keySet()), arg(ctx, 1));
        }
        return List.of();
    }
}
