package gg.drak.opendonut.collections;

import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.entity.Player;

/** {@code /collectionsleaderboard (overall|<category> (total|<collection>)|<collection>)} */
final class CollectionsLeaderboardCommand extends OdCommand {
    CollectionsLeaderboardCommand() {
        super("collectionsleaderboard", "collections");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        if (argCount(ctx) == 0) {
            CollectionLeaderboardMenus.openHub(player);
            return;
        }
        String first = arg(ctx, 0).toLowerCase(Locale.ROOT);
        if (first.equals("overall") || first.equals("all") || first.equals("total")) {
            CollectionLeaderboardMenus.openOverall(player);
            return;
        }
        CollectionCategory category = CollectionCategory.byName(first);
        if (category != null) {
            if (argCount(ctx) >= 2) {
                String second = arg(ctx, 1).toLowerCase(Locale.ROOT);
                if ((second.equals("total") || second.equals("all")) && category.summable()) {
                    CollectionLeaderboardMenus.openCategoryTotal(player, category);
                    return;
                }
                CollectionDefinition definition = CollectionCatalog.get(second);
                if (definition != null && definition.category() == category) {
                    CollectionLeaderboardMenus.openCollection(player, definition);
                    return;
                }
            }
            CollectionLeaderboardMenus.openCategory(player, category);
            return;
        }
        CollectionDefinition definition = CollectionCatalog.get(first);
        if (definition != null) {
            CollectionLeaderboardMenus.openCollection(player, definition);
        } else {
            CollectionLeaderboardMenus.openHub(player);
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            List<String> options = new ArrayList<>(List.of("overall"));
            for (CollectionCategory category : CollectionCategory.values()) {
                options.add(category.id());
            }
            options.addAll(CollectionCatalog.getDefinitions().keySet());
            return filter(options, arg(ctx, 0));
        }
        CollectionCategory category = argCount(ctx) == 2 ? CollectionCategory.byName(arg(ctx, 0)) : null;
        if (category != null) {
            List<String> options = new ArrayList<>(category.summable() ? List.of("total") : List.of());
            CollectionCatalog.in(category).forEach(definition -> options.add(definition.id()));
            return filter(options, arg(ctx, 1));
        }
        return List.of();
    }
}
