package gg.drak.opencore.community;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCoreEssentials;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.util.Durations;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

/**
 * {@code /community (list|info <id>|leaderboard <id>)}, and for staff
 * {@code create <id> <type>}, {@code setup <id> set (<activity>) <target> <points>},
 * {@code start <id>}, {@code timed <id> <duration>}, {@code finish <id>},
 * {@code cancel <id>} and {@code announce <id> <message>}.
 */
final class CommunityCommand extends OcCommand {
    private static final List<String> VIEW = List.of("list", "info", "leaderboard", "top", "view");
    private static final List<String> ADMIN = List.of("create", "setup", "start", "timed", "finish", "cancel", "announce");
    private static final int CHAT_TOP = 10;

    private final CommunityGoalsModule goals = OpenCoreEssentials.get().getCommunityGoals();

    CommunityCommand() {
        super("community", "community-goals");
    }

    @Override
    protected void execute(CommandContext ctx) {
        CommandSender sender = ctx.getCommandSender();
        String sub = argCount(ctx) == 0 ? "list" : arg(ctx, 0).toLowerCase(Locale.ROOT);
        switch (sub) {
            case "list" -> list(sender);
            case "info" -> info(ctx);
            case "leaderboard", "top", "view" -> leaderboard(ctx);
            default -> admin(ctx, sub);
        }
    }

    private void list(CommandSender sender) {
        List<CommunityGoal> running = goals.running();
        if (running.isEmpty()) {
            msg(sender, "community.none-running");
            return;
        }
        msg(sender, "community.running-header");
        for (CommunityGoal goal : running) {
            msg(sender, "community.running-line", "id", goal.getId(), "type", goal.getType().name());
        }
    }

    private void info(CommandContext ctx) {
        if (argCount(ctx) < 2) {
            msg(ctx, "community.usage-info");
            return;
        }
        Player player = player(ctx);
        CommunityGoal goal = player == null ? null : found(ctx, arg(ctx, 1));
        if (goal != null) {
            new CommunityMenus.Info(player, goal).open();
        }
    }

    private void leaderboard(CommandContext ctx) {
        if (argCount(ctx) < 2) {
            msg(ctx, "community.usage-leaderboard");
            return;
        }
        CommunityGoal goal = found(ctx, arg(ctx, 1));
        if (goal == null) {
            return;
        }
        if (goal.getStatus() == CommunityGoalStatus.CANCELLED) {
            msg(ctx, "community.was-cancelled");
            return;
        }
        if (ctx.getCommandSender() instanceof Player player) {
            new CommunityMenus.Ranking(player, goal).open();
            return;
        }
        List<CommunityGoal.Score> top = goal.leaderboard(CHAT_TOP);
        msg(ctx, "community.leaderboard-header", "id", goal.getId());
        if (top.isEmpty()) {
            msg(ctx, "community.leaderboard-empty");
        }
        for (int i = 0; i < top.size(); i++) {
            msg(ctx, "community.leaderboard-line", "rank", i + 1, "player", top.get(i).name(), "points", top.get(i).points());
        }
    }

    private void admin(CommandContext ctx, String sub) {
        if (!ADMIN.contains(sub)) {
            usage(ctx.getCommandSender());
            return;
        }
        if (!permitted(ctx, CommunityGoalsModule.ADMIN_PERMISSION)) {
            return;
        }
        CommandSender sender = ctx.getCommandSender();
        switch (sub) {
            case "create" -> {
                if (argCount(ctx) < 3) {
                    msg(sender, "community.usage-create");
                    return;
                }
                goals.create(sender, arg(ctx, 1), arg(ctx, 2));
            }
            case "setup" -> setup(ctx);
            case "start" -> {
                if (argCount(ctx) < 2) {
                    msg(sender, "community.usage-start");
                    return;
                }
                goals.start(sender, arg(ctx, 1), 0L);
            }
            case "timed" -> {
                if (argCount(ctx) != 3) {
                    msg(sender, "community.usage-timed");
                    return;
                }
                long duration = Durations.tryParseMillis(arg(ctx, 2));
                if (duration <= 0L) {
                    msg(sender, "community.bad-duration");
                    return;
                }
                goals.start(sender, arg(ctx, 1), duration);
            }
            case "finish" -> {
                if (argCount(ctx) < 2) {
                    msg(sender, "community.usage-finish");
                    return;
                }
                goals.finish(sender, arg(ctx, 1));
            }
            case "cancel" -> {
                if (argCount(ctx) < 2) {
                    msg(sender, "community.usage-cancel");
                    return;
                }
                goals.cancel(sender, arg(ctx, 1));
            }
            case "announce" -> {
                if (argCount(ctx) < 3) {
                    msg(sender, "community.usage-announce");
                    return;
                }
                goals.announce(sender, arg(ctx, 1), joinFrom(ctx, 2));
            }
            default -> usage(sender);
        }
    }

    /** {@code setup <id> set (<activity>) <target> <points>} */
    private void setup(CommandContext ctx) {
        int count = argCount(ctx);
        if (count < 5 || count > 6 || !arg(ctx, 2).equalsIgnoreCase("set")) {
            msg(ctx, "community.usage-setup");
            return;
        }
        String activity = count == 6 ? arg(ctx, 3) : null;
        String target = count == 6 ? arg(ctx, 4) : arg(ctx, 3);
        long points;
        try {
            points = Long.parseLong(arg(ctx, count - 1));
        } catch (NumberFormatException exception) {
            msg(ctx, "community.bad-points");
            return;
        }
        goals.setPoints(ctx.getCommandSender(), arg(ctx, 1), activity, target, points);
    }

    private CommunityGoal found(CommandContext ctx, String id) {
        CommunityGoal goal = goals.get(id);
        if (goal == null) {
            msg(ctx, "community.unknown");
        }
        return goal;
    }

    private void usage(CommandSender sender) {
        msg(sender, "community.usage");
        if (PermissionHelper.has(sender, CommunityGoalsModule.ADMIN_PERMISSION)) {
            msg(sender, "community.usage-admin");
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        int count = argCount(ctx);
        boolean admin = PermissionHelper.has(ctx.getCommandSender(), CommunityGoalsModule.ADMIN_PERMISSION);
        if (count == 1) {
            List<String> options = new ArrayList<>(VIEW);
            if (admin) {
                options.addAll(ADMIN);
            }
            return filter(options, arg(ctx, 0));
        }
        String sub = arg(ctx, 0).toLowerCase(Locale.ROOT);
        if (count == 2 && (VIEW.contains(sub) || (admin && ADMIN.contains(sub))) && !sub.equals("list")) {
            return filter(goals.ids(), arg(ctx, 1));
        }
        if (!admin) {
            return List.of();
        }
        if (count == 3 && sub.equals("create")) {
            return filter(Arrays.stream(CommunityGoalType.values()).map(Enum::name).toList(), arg(ctx, 2));
        }
        if (count == 3 && sub.equals("timed")) {
            return filter(List.of("1h", "1d", "7d", "10d", "30d"), arg(ctx, 2));
        }
        if (!sub.equals("setup")) {
            return List.of();
        }
        CommunityGoal goal = goals.get(arg(ctx, 1));
        if (count == 3) {
            return filter(List.of("set"), arg(ctx, 2));
        }
        if (goal == null || !arg(ctx, 2).equalsIgnoreCase("set")) {
            return List.of();
        }
        if (count == 4) {
            List<String> options = new ArrayList<>(goal.getType() == CommunityGoalType.BOTH
                    ? List.of("mining", "killing")
                    : List.of(goal.getType().getTargetKey()));
            if (goal.getType() != CommunityGoalType.BOTH) {
                options.addAll(targets(goal.getType()));
            }
            return filter(options, arg(ctx, 3));
        }
        if (count == 5 && goal.getType() == CommunityGoalType.BOTH) {
            CommunityGoalType activity = CommunityGoalType.parseActivity(arg(ctx, 3));
            if (activity == null) {
                return List.of();
            }
            List<String> options = new ArrayList<>(List.of(activity.getTargetKey()));
            options.addAll(targets(activity));
            return filter(options, arg(ctx, 4));
        }
        return List.of();
    }

    private static List<String> targets(CommunityGoalType activity) {
        List<String> out = new ArrayList<>();
        if (activity == CommunityGoalType.MINING) {
            for (Material material : Material.values()) {
                if (material.isBlock() && !material.isAir()) {
                    out.add(material.name().toLowerCase(Locale.ROOT));
                }
            }
        } else {
            for (EntityType type : EntityType.values()) {
                if (type.isAlive()) {
                    out.add(type.name().toLowerCase(Locale.ROOT));
                }
            }
        }
        return out;
    }
}
