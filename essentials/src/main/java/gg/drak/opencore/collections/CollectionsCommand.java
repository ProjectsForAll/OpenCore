package gg.drak.opencore.collections;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCoreEssentials;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.config.Lang;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * {@code /collections ((player)|open <daily|<collection>>|collect <all|<category>|<collection> (tier)>|shop)}.
 * {@code daily} names the daily goals for {@code open} and {@code collect}.
 */
final class CollectionsCommand extends OcCommand {
    private static final String PERMISSION = "opencore.commands.collections.default";
    private static final String OTHERS = "opencore.commands.collections.others";

    CollectionsCommand() {
        super("collections", "collections");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player viewer = player(ctx);
        if (viewer == null || !permitted(ctx, PERMISSION)) {
            return;
        }
        CollectionsModule module = OpenCoreEssentials.get().getCollections();
        String first = argCount(ctx) >= 1 ? arg(ctx, 0).toLowerCase(Locale.ROOT) : "";
        switch (first) {
            case "open" -> {
                open(viewer, module, argCount(ctx) >= 2 ? arg(ctx, 1) : "");
                return;
            }
            case "collect", "claim" -> {
                collect(ctx, viewer, module);
                return;
            }
            case "shop" -> {
                if (permitted(ctx, CollectionShopCommand.PERMISSION)) {
                    module.getShop().open(viewer);
                }
                return;
            }
            default -> {
            }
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

    private void open(Player viewer, CollectionsModule module, String name) {
        if (name.equalsIgnoreCase(CollectionsModule.DAILY) && module.getDaily().enabled()) {
            module.progress(viewer.getUniqueId(), viewer.getName())
                    .thenAccept(progress -> CollectionMenus.openDaily(viewer, progress));
            return;
        }
        CollectionDefinition definition = CollectionCatalog.get(name.toLowerCase(Locale.ROOT));
        if (definition == null) {
            msg(viewer, "collections.unknown", "collection", name);
            return;
        }
        module.progress(viewer.getUniqueId(), viewer.getName())
                .thenAccept(progress -> CollectionMenus.openDetail(viewer, progress, definition));
    }

    /** {@code collect <all|<category>|<collection> (tier)>}; {@code daily} is a category here. */
    private void collect(CommandContext ctx, Player viewer, CollectionsModule module) {
        if (argCount(ctx) < 2) {
            msg(viewer, "collections.collect-usage");
            return;
        }
        String name = arg(ctx, 1).toLowerCase(Locale.ROOT);
        if (name.equals("all")) {
            CollectionMenus.collect(viewer, CollectionCatalog.getDefinitions().values(), true,
                    Lang.text("collections.collect-all-target"));
            return;
        }
        if (name.equals(CollectionsModule.DAILY)) {
            CollectionMenus.collect(viewer, List.of(), true, Lang.text("menus.collections.daily.target"));
            return;
        }
        CollectionCategory category = CollectionCategory.byName(name);
        if (category != null) {
            CollectionMenus.collect(viewer, CollectionCatalog.in(category), false, category.getDisplayName());
            return;
        }
        CollectionDefinition definition = CollectionCatalog.get(name);
        if (definition == null) {
            msg(viewer, "collections.unknown-collect", "target", arg(ctx, 1));
            return;
        }
        if (argCount(ctx) < 3) {
            CollectionMenus.collect(viewer, List.of(definition), false, definition.displayName());
            return;
        }
        int level = tier(arg(ctx, 2));
        if (level < 1 || level > definition.levels()) {
            msg(viewer, "collections.invalid-tier", "tier", arg(ctx, 2), "levels", definition.levels());
            return;
        }
        CollectionMenus.sendCollected(viewer, module.collect(viewer, definition, level),
                Lang.text("collections.collect-level-target", "collection", definition.displayName(), "level", level));
    }

    /** A level as a number or a roman numeral (I to X); 0 when it is neither. */
    private static int tier(String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException ignored) {
            for (int level = 1; level <= 10; level++) {
                if (CollectionMenus.roman(level).equalsIgnoreCase(raw.trim())) {
                    return level;
                }
            }
            return 0;
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            List<String> options = new ArrayList<>(List.of("open", "collect", "shop"));
            if (PermissionHelper.has(ctx.getCommandSender(), OTHERS)) {
                options.addAll(onlineNames(arg(ctx, 0)));
            }
            return filter(options, arg(ctx, 0));
        }
        String first = arg(ctx, 0).toLowerCase(Locale.ROOT);
        if (argCount(ctx) == 2 && first.equals("open")) {
            List<String> options = new ArrayList<>(CollectionCatalog.getDefinitions().keySet());
            options.add(CollectionsModule.DAILY);
            return filter(options, arg(ctx, 1));
        }
        if (argCount(ctx) == 2 && (first.equals("collect") || first.equals("claim"))) {
            List<String> options = new ArrayList<>(List.of("all", CollectionsModule.DAILY));
            for (CollectionCategory category : CollectionCategory.values()) {
                options.add(category.id());
            }
            options.addAll(CollectionCatalog.getDefinitions().keySet());
            return filter(options, arg(ctx, 1));
        }
        if (argCount(ctx) == 3 && (first.equals("collect") || first.equals("claim"))) {
            return filter(claimableLevels(ctx), arg(ctx, 2));
        }
        return List.of();
    }

    /** The completed, unclaimed levels of the named collection, for the sender's own collections. */
    private static List<String> claimableLevels(CommandContext ctx) {
        CollectionDefinition definition = CollectionCatalog.get(arg(ctx, 1).toLowerCase(Locale.ROOT));
        if (definition == null || !(ctx.getCommandSender() instanceof Player player)) {
            return List.of();
        }
        CollectionsModule.Progress progress = OpenCoreEssentials.get().getCollections()
                .progress(player.getUniqueId(), player.getName()).getNow(null);
        List<String> levels = new ArrayList<>();
        if (progress == null) {
            return levels;
        }
        for (int level = 1; level <= definition.tier(progress.amount(definition.id())); level++) {
            if (!progress.isClaimed(definition.id(), level)) {
                levels.add(String.valueOf(level));
            }
        }
        return levels;
    }
}
