package gg.drak.opencore.karma;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCoreEssentials;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * {@code /wb ((on|off) (player))} and {@code /gg ((on|off) (player))}. With no arguments
 * it opens a one-button toggle menu; naming another player needs
 * {@value KarmaModule#ADMIN_PERMISSION}.
 */
final class KarmaToggleCommand extends OcCommand {
    private final KarmaModule.Mode mode;

    KarmaToggleCommand(KarmaModule.Mode mode) {
        super(mode.getCommand(), "karma");
        this.mode = mode;
    }

    private KarmaModule karma() {
        return OpenCoreEssentials.get().getKarma();
    }

    @Override
    protected void execute(CommandContext ctx) {
        if (argCount(ctx) == 0) {
            Player player = player(ctx);
            if (player != null) {
                new ToggleMenu(player, player.getUniqueId(), player.getName()).open();
            }
            return;
        }
        String state = arg(ctx, 0).toLowerCase(Locale.ROOT);
        if (!state.equals("on") && !state.equals("off")) {
            msg(ctx, "karma.toggle.usage", "command", mode.getCommand());
            return;
        }
        boolean enabled = state.equals("on");
        if (argCount(ctx) == 1) {
            Player player = player(ctx);
            if (player != null) {
                karma().setAuto(player.getUniqueId(), mode, enabled);
                msg(player, "karma.toggle." + mode.getKey(), "state", stateText(enabled));
            }
            return;
        }
        if (!permitted(ctx, KarmaModule.ADMIN_PERMISSION)) {
            return;
        }
        OfflinePlayer target = known(ctx, arg(ctx, 1)).orElse(null);
        if (target == null) {
            return;
        }
        karma().setAuto(target.getUniqueId(), mode, enabled);
        msg(ctx, "karma.toggle." + mode.getKey() + "-other", "player", target.getName(), "state", stateText(enabled));
    }

    private String stateText(boolean enabled) {
        return plugin.getMessages().raw(enabled ? "karma.toggle.on" : "karma.toggle.off");
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            return filter(List.of("on", "off"), arg(ctx, 0));
        }
        if (argCount(ctx) == 2 && PermissionHelper.has(ctx.getCommandSender(), KarmaModule.ADMIN_PERMISSION)) {
            return onlineNames(arg(ctx, 1));
        }
        return List.of();
    }

    private final class ToggleMenu extends Menu {
        private final UUID target;
        private final String targetName;

        ToggleMenu(Player viewer, UUID target, String targetName) {
            super(viewer, plugin.getMessages().raw("karma.toggle." + mode.getKey() + "-title"), 3);
            this.target = target;
            this.targetName = targetName;
        }

        @Override
        protected void draw() {
            boolean enabled = karma().isAuto(target, mode);
            set(13, Items.of(enabled ? Material.LIME_DYE : Material.GRAY_DYE)
                    .name(plugin.getMessages().raw("karma.toggle." + mode.getKey() + "-title"))
                    .lore(plugin.getMessages().lines("karma.toggle.button-lore", "player", targetName,
                            "state", stateText(enabled), "next", stateText(!enabled)))
                    .build(), Click.of(() -> {
                        boolean next = !karma().isAuto(target, mode);
                        karma().setAuto(target, mode, next);
                        msg(getPlayer(), "karma.toggle." + mode.getKey(), "state", stateText(next));
                        refresh();
                    }));
        }
    }
}
