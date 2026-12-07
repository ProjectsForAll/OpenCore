package gg.drak.opencore.credits;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.settings.Setting;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * {@code /credits (<target> (get|<add|set|remove> <amount>))}, the same shape as
 * {@code /gems} and {@code /shards}, with add/set/remove needing {@code opencore.credits.admin};
 * plus {@code /credits pay|ask <player> <amount>} and {@code /credits accept|deny}.
 *
 * <p>{@code /credits get <player>} and {@code /credits set|add|remove <player> <amount>}
 * keep working because web store deliveries are set up with those commands.
 */
final class CreditsCommand extends OcCommand {
    private static final String USE = "opencore.commands.credits.default";
    private static final String PAY = "opencore.commands.credits.pay";
    private static final String ADMIN = "opencore.commands.credits.admin";
    private final CreditsModule credits = OpenCore.getInstance().getCredits();

    CreditsCommand() {
        super("credits", "credits");
    }

    @Override
    protected void execute(CommandContext ctx) {
        if (!permitted(ctx, USE)) {
            return;
        }
        String sub = arg(ctx, 0).toLowerCase(Locale.ROOT);
        switch (sub) {
            case "" -> {
                Player player = player(ctx);
                if (player != null) {
                    msg(ctx, "credits.balance", "amount", credits.format(credits.balance(player.getUniqueId())));
                }
            }
            case "get" -> showOther(ctx, arg(ctx, 1));
            case "pay", "ask" -> transfer(ctx, sub.equals("pay"));
            case "accept", "deny" -> {
                Player player = player(ctx);
                if (player != null && permitted(ctx, PAY)) {
                    if (sub.equals("accept")) {
                        credits.getRequests().accept(player);
                    } else {
                        credits.getRequests().deny(player);
                    }
                }
            }
            case "set", "add", "remove" -> admin(ctx, sub, 1);
            default -> {
                String action = argCount(ctx) >= 2 ? arg(ctx, 1).toLowerCase(Locale.ROOT) : "get";
                switch (action) {
                    case "get" -> showOther(ctx, arg(ctx, 0));
                    case "set", "add", "remove" -> admin(ctx, action, 0);
                    default -> msg(ctx, "credits.usage");
                }
            }
        }
    }

    private void showOther(CommandContext ctx, String name) {
        known(ctx, name).ifPresent(target -> msg(ctx, "credits.balance-other",
                "player", target.getName(), "amount", credits.format(credits.balance(target.getUniqueId()))));
    }

    private void transfer(CommandContext ctx, boolean pay) {
        Player player = player(ctx);
        if (player == null || !permitted(ctx, PAY)) {
            return;
        }
        if (argCount(ctx) < 3) {
            msg(ctx, "credits.usage");
            return;
        }
        Player target = online(ctx, arg(ctx, 1));
        if (target == null) {
            return;
        }
        if (target.equals(player)) {
            msg(ctx, "credits.self");
            return;
        }
        long amount = parse(arg(ctx, 2));
        if (amount <= 0) {
            msg(ctx, "credits.invalid-amount");
            return;
        }
        if (!pay) {
            credits.getRequests().send(player, target, amount);
            return;
        }
        if (!plugin.getPlayerSettings().is(target, Setting.PAYMENTS)) {
            msg(ctx, "economy.payments-disabled", "player", target.getName());
            return;
        }
        if (!credits.getStore().transfer(player.getUniqueId(), target.getUniqueId(), amount)) {
            msg(ctx, "credits.insufficient");
            return;
        }
        String formatted = credits.format(amount);
        msg(ctx, "credits.pay-success", "player", target.getName(), "amount", formatted);
        if (plugin.getPlayerSettings().is(target, Setting.PAY_ALERTS)) {
            msg(target, "credits.pay-received", "player", player.getName(), "amount", formatted);
        }
    }

    /** {@code playerArg} is the index of the player argument; the amount is always the third. */
    private void admin(CommandContext ctx, String action, int playerArg) {
        if (!permitted(ctx, ADMIN)) {
            return;
        }
        if (argCount(ctx) < 3) {
            msg(ctx, "credits.usage");
            return;
        }
        OfflinePlayer target = known(ctx, arg(ctx, playerArg)).orElse(null);
        if (target == null) {
            return;
        }
        long amount = parse(arg(ctx, 2));
        if (amount < 0 || (amount == 0 && !action.equals("set"))) {
            msg(ctx, "credits.invalid-amount");
            return;
        }
        boolean ok = switch (action) {
            case "add" -> credits.getStore().deposit(target.getUniqueId(), amount);
            case "remove" -> credits.getStore().withdraw(target.getUniqueId(), amount);
            default -> {
                credits.getStore().set(target.getUniqueId(), amount);
                yield true;
            }
        };
        msg(ctx, ok ? "credits.admin-success" : "credits.admin-failed", "player", target.getName(),
                "amount", credits.format(credits.balance(target.getUniqueId())));
    }

    private static long parse(String input) {
        try {
            return Long.parseLong(input.trim());
        } catch (NumberFormatException exception) {
            return -1L;
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        boolean admin = PermissionHelper.has(ctx.getCommandSender(), ADMIN);
        if (argCount(ctx) == 1) {
            List<String> options = new ArrayList<>();
            if (PermissionHelper.has(ctx.getCommandSender(), PAY)) {
                options.addAll(List.of("pay", "ask", "accept", "deny"));
            }
            options.addAll(onlineNames(""));
            return filter(options, arg(ctx, 0));
        }
        String sub = arg(ctx, 0).toLowerCase(Locale.ROOT);
        boolean keyword = List.of("pay", "ask", "accept", "deny", "get", "set", "add", "remove").contains(sub);
        if (argCount(ctx) == 2) {
            if (!keyword) {
                return filter(admin ? List.of("get", "add", "set", "remove") : List.of("get"), arg(ctx, 1));
            }
            return sub.equals("accept") || sub.equals("deny") ? List.of() : onlineNames(arg(ctx, 1));
        }
        boolean amountNext = keyword ? List.of("pay", "ask", "set", "add", "remove").contains(sub)
                : admin && List.of("add", "set", "remove").contains(arg(ctx, 1).toLowerCase(Locale.ROOT));
        if (argCount(ctx) == 3 && amountNext) {
            return filter(List.of("1", "10", "100", "1000"), arg(ctx, 2));
        }
        return List.of();
    }
}
