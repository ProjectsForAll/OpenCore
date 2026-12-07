package gg.drak.opencore.leaderboards;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * {@code /leaderboard} — the menus for players; for admins ({@code opencore.admin}):
 * {@code spawn <board> (id)}, {@code remove (id)}, {@code refresh}, {@code info},
 * {@code holotp <id>}.
 */
final class LeaderboardCommand extends OcCommand {
    private static final String ADMIN = "opencore.commands.leaderboard.admin";
    private final LeaderboardsModule module = OpenCore.getInstance().getLeaderboards();
    private final Holograms holograms = OpenCore.getInstance().getLeaderboards().getHolograms();

    LeaderboardCommand() {
        super("leaderboard", "leaderboards");
    }

    @Override
    protected void execute(CommandContext ctx) {
        String action = arg(ctx, 0).toLowerCase(Locale.ROOT);
        if (action.isEmpty() || !PermissionHelper.has(ctx.getCommandSender(), ADMIN)) {
            Player player = player(ctx);
            if (player != null) {
                LeaderboardMenus.openHub(player);
            }
            return;
        }
        switch (action) {
            case "spawn" -> {
                Player player = player(ctx);
                Board board = plugin.getLeaderboards().board(arg(ctx, 1));
                if (player == null) {
                    return;
                }
                if (board == null) {
                    msg(player, "leaderboards.usage");
                    return;
                }
                String id = argCount(ctx) >= 3 ? arg(ctx, 2).toLowerCase(Locale.ROOT) : board.id();
                // A text display grows upward from its location, so the bottom line sits where the player stands.
                holograms.create(id, board, player.getLocation());
                msg(player, "leaderboards.hologram-spawned", "id", id, "board", board.id());
            }
            case "remove" -> {
                String id = argCount(ctx) >= 2 ? arg(ctx, 1).toLowerCase(Locale.ROOT) : nearest(ctx);
                if (id == null || !holograms.remove(id)) {
                    msg(ctx, "leaderboards.hologram-unknown", "id", id == null ? "?" : id);
                } else {
                    msg(ctx, "leaderboards.hologram-removed", "id", id);
                }
            }
            case "refresh" -> module.refresh().thenRun(() -> {
                holograms.refreshAll();
                msg(ctx, "leaderboards.refreshed");
            });
            case "info" -> {
                if (holograms.all().isEmpty()) {
                    msg(ctx, "leaderboards.hologram-none");
                }
                for (Holograms.Hologram hologram : holograms.all()) {
                    msg(ctx, "leaderboards.hologram-entry", "id", hologram.id(), "board", hologram.board().id(),
                            "location", hologram.location().describe());
                }
            }
            case "holotp" -> {
                Player player = player(ctx);
                Holograms.Hologram hologram = holograms.get(arg(ctx, 1).toLowerCase(Locale.ROOT));
                if (player == null) {
                    return;
                }
                Location location = hologram == null ? null : hologram.location().toLocation();
                if (location == null) {
                    msg(player, "leaderboards.hologram-unknown", "id", arg(ctx, 1));
                    return;
                }
                Compat.teleportAsync(player, location);
            }
            default -> msg(ctx, "leaderboards.usage");
        }
    }

    private String nearest(CommandContext ctx) {
        if (!(ctx.getCommandSender() instanceof Player player)) {
            return null;
        }
        String best = null;
        double bestDistance = 25;
        for (Holograms.Hologram hologram : holograms.all()) {
            Location location = hologram.location().toLocation();
            if (location != null && location.getWorld() == player.getWorld()) {
                double distance = location.distanceSquared(player.getLocation());
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = hologram.id();
                }
            }
        }
        return best;
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (!PermissionHelper.has(ctx.getCommandSender(), ADMIN)) {
            return List.of();
        }
        if (argCount(ctx) == 1) {
            return filter(List.of("spawn", "remove", "refresh", "info", "holotp"), arg(ctx, 0));
        }
        if (argCount(ctx) == 2) {
            String action = arg(ctx, 0).toLowerCase(Locale.ROOT);
            if (action.equals("spawn")) {
                return filter(plugin.getLeaderboards().boards().stream().map(Board::id).toList(), arg(ctx, 1));
            }
            if (action.equals("remove") || action.equals("holotp")) {
                List<String> ids = new ArrayList<>();
                holograms.all().forEach(hologram -> ids.add(hologram.id()));
                return filter(ids, arg(ctx, 1));
            }
        }
        return List.of();
    }
}
