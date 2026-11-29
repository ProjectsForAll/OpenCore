package gg.drak.opencore.statsync;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.Menu;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * {@code /<name> sync <all|<player>>}: raises a player's (or everyone's) figures to their
 * vanilla statistics. Players confirm in a menu first; the console runs it directly.
 * Messages are read from {@code <messages>.sync-*}.
 */
public class StatsSyncCommand extends OcCommand {
    private final String permission;
    private final String messages;
    private final String label;
    private final Function<OfflinePlayer, CompletableFuture<StatsSync.Result>> one;
    private final Supplier<CompletableFuture<StatsSync.Result>> all;

    /**
     * @param label what is synced, as shown in the confirm menu ("Collections")
     */
    public StatsSyncCommand(String name, String feature, String permission, String messages, String label,
                            Function<OfflinePlayer, CompletableFuture<StatsSync.Result>> one,
                            Supplier<CompletableFuture<StatsSync.Result>> all) {
        super(name, feature);
        this.permission = permission;
        this.messages = messages;
        this.label = label;
        this.one = one;
        this.all = all;
    }

    /** What is synced, from {@code menus.stats-sync.labels.<messages>} in {@code messages.yml}, else the built-in label. */
    private String label() {
        String configured = Lang.text("menus.stats-sync.labels." + messages);
        return configured.isEmpty() ? label : configured;
    }

    @Override
    protected void execute(CommandContext ctx) {
        if (!permitted(ctx, permission)) {
            return;
        }
        if (!arg(ctx, 0).equalsIgnoreCase("sync") || argCount(ctx) < 2) {
            msg(ctx, messages + ".admin-usage");
            return;
        }
        String who = arg(ctx, 1);
        OfflinePlayer target = null;
        if (!who.equalsIgnoreCase("all")) {
            target = known(ctx, who).orElse(null);
            if (target == null) {
                return;
            }
        }
        String name = target == null ? null : target.getName() == null ? who : target.getName();
        OfflinePlayer chosen = target;
        Runnable run = () -> start(ctx.getCommandSender(), chosen, name);
        if (ctx.getCommandSender() instanceof Player player) {
            new ConfirmMenu(player, name, run).open();
        } else {
            run.run();
        }
    }

    private void start(CommandSender sender, OfflinePlayer target, String name) {
        msg(sender, messages + ".sync-started", "target", name == null ? "all players" : name);
        CompletableFuture<StatsSync.Result> sync = target == null ? all.get() : one.apply(target);
        sync.whenComplete((result, error) -> {
            if (error != null) {
                plugin.logSevere("/" + getCommandName() + " sync failed", error);
                msg(sender, "general.error");
            } else if (!result.folder()) {
                msg(sender, messages + ".sync-no-folder");
            } else {
                msg(sender, messages + ".sync-done", "count", result.synced(), "missing", result.missing(),
                        "target", name == null ? "all players" : name);
            }
        });
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (!PermissionHelper.has(ctx.getCommandSender(), permission)) {
            return List.of();
        }
        if (argCount(ctx) == 1) {
            return filter(List.of("sync"), arg(ctx, 0));
        }
        if (argCount(ctx) == 2 && arg(ctx, 0).equalsIgnoreCase("sync")) {
            List<String> options = new ArrayList<>(List.of("all"));
            options.addAll(onlineNames(arg(ctx, 1)));
            return filter(options, arg(ctx, 1).toLowerCase(Locale.ROOT));
        }
        return List.of();
    }

    private final class ConfirmMenu extends Menu {
        private final String target;
        private final Runnable confirm;

        ConfirmMenu(Player player, String target, Runnable confirm) {
            super(player, Lang.text("menus.stats-sync.title", "label", label().toLowerCase(Locale.ROOT)), 3);
            this.target = target;
            this.confirm = confirm;
        }

        @Override
        protected void draw() {
            String who = target == null ? Lang.text("menus.stats-sync.every-player") : target;
            set(11, Items.of(Material.LIME_CONCRETE).name(Lang.text("menus.stats-sync.confirm.name"))
                    .lore(Lang.lines("menus.stats-sync.confirm.lore", "target", who, "label", label().toLowerCase(Locale.ROOT))).build(),
                    Click.of(() -> {
                        getPlayer().closeInventory();
                        confirm.run();
                    }));
            set(13, Items.of(Material.WRITABLE_BOOK).name(Lang.text("menus.stats-sync.info.name", "label", label()))
                    .lore(Lang.lines("menus.stats-sync.info.lore", "target", who)).build());
            set(15, Items.of(Material.RED_CONCRETE).name(Lang.text("menus.stats-sync.cancel")).build(),
                    Click.of(() -> getPlayer().closeInventory()));
        }
    }
}
