package gg.drak.opendonut.credits;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.settings.Setting;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * {@code /credits (player)}, {@code /credits get <player>},
 * {@code /credits pay|ask <player> <amount>}, {@code /credits accept|deny}, and for
 * {@code donutcredits.admin}: {@code /credits set|add|remove <player> <amount>}.
 */
final class CreditsCommand extends OdCommand {
    private static final String USE = "donutcredits.use";
    private static final String PAY = "donutcredits.pay";
    private static final String ADMIN = "donutcredits.admin";
    private final CreditsModule credits;

    CreditsCommand(DonutSMPCore plugin, CreditsModule credits) {
        super(plugin, "credits", "credits");
        this.credits = credits;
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
                        credits.requests().accept(player);
                    } else {
                        credits.requests().deny(player);
                    }
                }
            }
            case "set", "add", "remove" -> admin(ctx, sub);
            default -> showOther(ctx, arg(ctx, 0));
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
            credits.requests().send(player, target, amount);
            return;
        }
        if (!plugin.playerSettings().is(target, Setting.PAYMENTS)) {
            msg(ctx, "economy.payments-disabled", "player", target.getName());
            return;
        }
        if (!credits.store().transfer(player.getUniqueId(), target.getUniqueId(), amount)) {
            msg(ctx, "credits.insufficient");
            return;
        }
        String formatted = credits.format(amount);
        msg(ctx, "credits.pay-success", "player", target.getName(), "amount", formatted);
        if (plugin.playerSettings().is(target, Setting.PAY_ALERTS)) {
            msg(target, "credits.pay-received", "player", player.getName(), "amount", formatted);
        }
    }

    private void admin(CommandContext ctx, String action) {
        if (!permitted(ctx, ADMIN)) {
            return;
        }
        if (argCount(ctx) < 3) {
            msg(ctx, "credits.usage");
            return;
        }
        OfflinePlayer target = known(ctx, arg(ctx, 1)).orElse(null);
        if (target == null) {
            return;
        }
        long amount = parse(arg(ctx, 2));
        if (amount < 0 || (amount == 0 && !action.equals("set"))) {
            msg(ctx, "credits.invalid-amount");
            return;
        }
        boolean ok = switch (action) {
            case "add" -> credits.store().deposit(target.getUniqueId(), amount);
            case "remove" -> credits.store().withdraw(target.getUniqueId(), amount);
            default -> {
                credits.store().set(target.getUniqueId(), amount);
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
        if (argCount(ctx) == 1) {
            List<String> options = new ArrayList<>(List.of("get"));
            if (ctx.getCommandSender().hasPermission(PAY)) {
                options.addAll(List.of("pay", "ask", "accept", "deny"));
            }
            if (ctx.getCommandSender().hasPermission(ADMIN)) {
                options.addAll(List.of("set", "add", "remove"));
            }
            return filter(options, arg(ctx, 0));
        }
        String sub = arg(ctx, 0).toLowerCase(Locale.ROOT);
        if (argCount(ctx) == 2 && !sub.equals("accept") && !sub.equals("deny")) {
            return onlineNames(arg(ctx, 1));
        }
        if (argCount(ctx) == 3 && List.of("pay", "ask", "set", "add", "remove").contains(sub)) {
            return filter(List.of("1", "10", "100", "1000"), arg(ctx, 2));
        }
        return List.of();
    }
}
