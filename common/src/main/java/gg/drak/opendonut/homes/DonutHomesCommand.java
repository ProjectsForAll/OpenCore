package gg.drak.opendonut.homes;

import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.util.Players;
import host.plas.bou.commands.CommandContext;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;

/**
 * {@code /donuthomes import cmi (<player>|all)}: copies homes from a legacy CMI database
 * into OpenDonut homes, for every CMI player unless one is named. Names a player already
 * uses are skipped, so running it again only adds what is missing.
 */
final class DonutHomesCommand extends OdCommand {
    DonutHomesCommand() {
        super("donuthomes", "homes");
    }

    @Override
    protected void execute(CommandContext ctx) {
        CommandSender sender = ctx.getCommandSender();
        if (!arg(ctx, 0).equalsIgnoreCase("import") || !arg(ctx, 1).equalsIgnoreCase("cmi") || argCount(ctx) > 3) {
            msg(sender, "homes.donuthomes-usage");
            return;
        }
        File file = CmiHomes.databaseFile();
        if (!file.isFile()) {
            msg(sender, "homes.cmi-unavailable", "path", file.getPath());
            return;
        }
        String who = argCount(ctx) >= 3 ? arg(ctx, 2) : "all";
        boolean all = who.equalsIgnoreCase("all");
        UUID uuid = all ? null : Players.known(who).map(OfflinePlayer::getUniqueId).orElse(null);
        msg(sender, "homes.cmi-importing");
        plugin.getDatabase().supply(() -> CmiHomes.importHomes(file, uuid, all ? null : who))
                .thenAccept(result -> msg(sender, "homes.cmi-imported", "players", result.players(), "homes", result.homes()))
                .exceptionally(throwable -> {
                    msg(sender, "general.error");
                    return null;
                });
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return switch (argCount(ctx)) {
            case 1 -> filter(List.of("import"), arg(ctx, 0));
            case 2 -> arg(ctx, 0).equalsIgnoreCase("import") ? filter(List.of("cmi"), arg(ctx, 1)) : List.of();
            case 3 -> {
                if (!arg(ctx, 0).equalsIgnoreCase("import") || !arg(ctx, 1).equalsIgnoreCase("cmi")) {
                    yield List.of();
                }
                List<String> options = new ArrayList<>(List.of("all"));
                options.addAll(onlineNames(""));
                yield filter(options, arg(ctx, 2));
            }
            default -> List.of();
        };
    }
}
