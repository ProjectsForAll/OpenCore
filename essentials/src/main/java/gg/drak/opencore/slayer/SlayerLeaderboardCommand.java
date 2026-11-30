package gg.drak.opencore.slayer;

import gg.drak.opencore.command.OcCommand;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.entity.Player;

/** {@code /slayerlb (overall|<category> (total|<mob>)|<mob>)} */
final class SlayerLeaderboardCommand extends OcCommand {
    SlayerLeaderboardCommand() {
        super("slayerlb", "slayer");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        if (argCount(ctx) == 0) {
            SlayerLeaderboardMenus.openHub(player);
            return;
        }
        String first = arg(ctx, 0).toLowerCase(Locale.ROOT);
        if (first.equals("overall") || first.equals("all") || first.equals("total")) {
            SlayerLeaderboardMenus.openOverall(player);
            return;
        }
        SlayerCategory category = SlayerCategory.byName(first);
        if (category != null) {
            if (argCount(ctx) >= 2) {
                String second = arg(ctx, 1).toLowerCase(Locale.ROOT);
                if (second.equals("total") || second.equals("all")) {
                    SlayerLeaderboardMenus.openCategoryTotal(player, category);
                    return;
                }
                SlayerDefinition definition = SlayerCatalog.get(second);
                if (definition != null && definition.category() == category) {
                    SlayerLeaderboardMenus.openMob(player, definition);
                    return;
                }
            }
            SlayerLeaderboardMenus.openCategory(player, category);
            return;
        }
        SlayerDefinition definition = SlayerCatalog.get(first);
        if (definition != null) {
            SlayerLeaderboardMenus.openMob(player, definition);
        } else {
            SlayerLeaderboardMenus.openHub(player);
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            List<String> options = new ArrayList<>(List.of("overall"));
            for (SlayerCategory category : SlayerCatalog.categories()) {
                options.add(category.id());
            }
            options.addAll(SlayerCatalog.getDefinitions().keySet());
            return filter(options, arg(ctx, 0));
        }
        SlayerCategory category = argCount(ctx) == 2 ? SlayerCategory.byName(arg(ctx, 0)) : null;
        if (category != null) {
            List<String> options = new ArrayList<>(List.of("total"));
            SlayerCatalog.in(category).forEach(definition -> options.add(definition.id()));
            return filter(options, arg(ctx, 1));
        }
        return List.of();
    }
}
