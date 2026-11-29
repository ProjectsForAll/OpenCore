package gg.drak.opencore.progression;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.OpenCoreEssentials;
import gg.drak.opencore.command.OcCommand;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.DoubleUnaryOperator;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * {@code /progression (gui|stars get (player)|exp get <category> (player)|skills (player))},
 * and for {@code opencore.progression.admin}:
 * {@code /progression exp <set|add|remove> <amount> <player> <category>}.
 */
final class ProgressionCommand extends OcCommand {
    private final ProgressionModule module = OpenCoreEssentials.get().getProgression();

    ProgressionCommand() {
        super("progression", "progression");
    }

    @Override
    protected void execute(CommandContext ctx) {
        String sub = arg(ctx, 0).toLowerCase(Locale.ROOT);
        switch (sub) {
            case "", "gui" -> {
                Player player = player(ctx);
                if (player != null) {
                    ProgressionMenus.openProgress(player, module.profile(player));
                }
            }
            case "stars" -> stars(ctx);
            case "exp", "experience" -> exp(ctx);
            case "skills" -> target(ctx, 1).ifPresent(target -> withProfile(target, profile -> {
                msg(ctx, "progression.skills-header", "player", profile.name());
                for (Skill skill : Skill.values()) {
                    msg(ctx, "progression.skills-entry", "skill", skill.getDisplayName(),
                            "level", module.skillLevel(profile, skill),
                            "xp", ProgressionModule.format(profile.skillXp(skill)));
                }
            }));
            default -> msg(ctx, "progression.usage");
        }
    }

    private void stars(CommandContext ctx) {
        String action = arg(ctx, 1).toLowerCase(Locale.ROOT);
        switch (action) {
            case "get" -> target(ctx, 2).ifPresent(target -> withProfile(target, profile ->
                    msg(ctx, "progression.stars-get", "player", profile.name(), "stars", module.stars(profile))));
            case "set", "add", "remove" -> msg(ctx, "progression.stars-derived");
            default -> msg(ctx, "progression.stars-usage");
        }
    }

    private void exp(CommandContext ctx) {
        String action = arg(ctx, 1).toLowerCase(Locale.ROOT);
        if (action.equals("get")) {
            ProgressionStat stat = ProgressionStat.byKey(arg(ctx, 2));
            if (stat == null) {
                msg(ctx, argCount(ctx) < 3 ? "progression.exp-usage" : "progression.unknown-category", "category", arg(ctx, 2));
                return;
            }
            target(ctx, 3).ifPresent(target -> withProfile(target, profile -> msg(ctx, "progression.exp-get",
                    "player", profile.name(), "category", stat.getDisplayName(),
                    "amount", ProgressionModule.format(profile.amount(stat)))));
            return;
        }
        if (!action.equals("set") && !action.equals("add") && !action.equals("remove")) {
            msg(ctx, "progression.exp-usage");
            return;
        }
        if (!permitted(ctx, ProgressionModule.ADMIN)) {
            return;
        }
        if (argCount(ctx) < 5) {
            msg(ctx, "progression.exp-usage");
            return;
        }
        double amount;
        try {
            amount = Double.parseDouble(arg(ctx, 2));
        } catch (NumberFormatException exception) {
            msg(ctx, "progression.invalid-amount", "amount", arg(ctx, 2));
            return;
        }
        if (!Double.isFinite(amount)) {
            msg(ctx, "progression.invalid-amount", "amount", arg(ctx, 2));
            return;
        }
        ProgressionStat stat = ProgressionStat.byKey(arg(ctx, 4));
        if (stat == null) {
            msg(ctx, "progression.unknown-category", "category", arg(ctx, 4));
            return;
        }
        OfflinePlayer target = known(ctx, arg(ctx, 3)).orElse(null);
        if (target == null) {
            return;
        }
        DoubleUnaryOperator change = switch (action) {
            case "set" -> current -> amount;
            case "add" -> current -> current + amount;
            default -> current -> current - amount;
        };
        String name = target.getName() == null ? arg(ctx, 3) : target.getName();
        module.modify(target, stat, change).thenAccept(value -> msg(ctx, "progression.exp-changed",
                "player", name, "category", stat.getDisplayName(), "amount", ProgressionModule.format(value)));
    }

    /** The player named at {@code index}, or the sender when there is none there. */
    private Optional<OfflinePlayer> target(CommandContext ctx, int index) {
        if (argCount(ctx) > index) {
            return known(ctx, arg(ctx, index));
        }
        if (ctx.getCommandSender() instanceof Player player) {
            return Optional.of(player);
        }
        msg(ctx, "progression.console-player");
        return Optional.empty();
    }

    private void withProfile(OfflinePlayer target, Consumer<Profile> action) {
        plugin.getDatabase().supply(() -> module.profile(target)).thenAccept(action);
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        int count = argCount(ctx);
        String first = arg(ctx, 0).toLowerCase(Locale.ROOT);
        boolean admin = PermissionHelper.has(ctx.getCommandSender(), ProgressionModule.ADMIN);
        if (count == 1) {
            return filter(List.of("gui", "stars", "exp", "skills"), arg(ctx, 0));
        }
        if (first.equals("skills") && count == 2) {
            return onlineNames(arg(ctx, 1));
        }
        if (first.equals("stars")) {
            return count == 2 ? filter(List.of("get"), arg(ctx, 1)) : count == 3 ? onlineNames(arg(ctx, 2)) : List.of();
        }
        if (!first.equals("exp") && !first.equals("experience")) {
            return List.of();
        }
        if (count == 2) {
            List<String> actions = new ArrayList<>(List.of("get"));
            if (admin) {
                actions.addAll(List.of("set", "add", "remove"));
            }
            return filter(actions, arg(ctx, 1));
        }
        List<String> categories = Arrays.stream(ProgressionStat.values()).map(ProgressionStat::key).toList();
        boolean get = arg(ctx, 1).equalsIgnoreCase("get");
        if (get) {
            return count == 3 ? filter(categories, arg(ctx, 2)) : count == 4 ? onlineNames(arg(ctx, 3)) : List.of();
        }
        if (!admin) {
            return List.of();
        }
        return switch (count) {
            case 3 -> filter(List.of("1", "10", "100", "1000"), arg(ctx, 2));
            case 4 -> onlineNames(arg(ctx, 3));
            case 5 -> filter(categories, arg(ctx, 4));
            default -> List.of();
        };
    }
}
