package gg.drak.opendonut.shards;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.settings.Setting;
import gg.drak.opendonut.util.Numbers;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * {@code /shards (player)}, {@code /shards pay <player> <amount>}, and for admins
 * ({@code donutsmpcore.shards.admin}) {@code /shards <give|take|set|reset> <player> (amount)}.
 */
final class ShardsCommand extends OdCommand {
    static final String ADMIN = "donutsmpcore.shards.admin";
    private final ShardsModule shards;

    ShardsCommand(DonutSMPCore plugin, ShardsModule shards) {
        super(plugin, "shards", "shards");
        this.shards = shards;
    }

    @Override
    protected void execute(CommandContext ctx) {
        String sub = arg(ctx, 0).toLowerCase(Locale.ROOT);
        switch (sub) {
            case "" -> {
                Player player = player(ctx);
                if (player != null) {
                    msg(ctx, "shards.balance", "amount", shards.format(shards.balance(player.getUniqueId())));
                }
            }
            case "pay" -> pay(ctx);
            case "give", "take", "set", "reset" -> admin(ctx, sub);
            default -> known(ctx, arg(ctx, 0)).ifPresent(target -> msg(ctx, "shards.balance-other",
                    "player", target.getName(), "amount", shards.format(shards.balance(target.getUniqueId()))));
        }
    }

    private void pay(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        if (argCount(ctx) < 3) {
            msg(ctx, "shards.usage");
            return;
        }
        Player target = online(ctx, arg(ctx, 1));
        if (target == null) {
            return;
        }
        if (target.equals(player)) {
            msg(ctx, "shards.pay-self");
            return;
        }
        double amount = Math.floor(Numbers.parsePositive(arg(ctx, 2)));
        if (Double.isNaN(amount) || amount < 1) {
            msg(ctx, "shards.invalid-amount");
            return;
        }
        if (!plugin.playerSettings().is(target, Setting.PAYMENTS)) {
            msg(ctx, "economy.payments-disabled", "player", target.getName());
            return;
        }
        if (!shards.store().transfer(player.getUniqueId(), target.getUniqueId(), amount)) {
            msg(ctx, "shards.insufficient");
            return;
        }
        String formatted = shards.format(amount);
        msg(ctx, "shards.pay-success", "player", target.getName(), "amount", formatted);
        if (plugin.playerSettings().is(target, Setting.PAY_ALERTS)) {
            msg(target, "shards.pay-received", "player", player.getName(), "amount", formatted);
        }
    }

    private void admin(CommandContext ctx, String action) {
        if (!permitted(ctx, ADMIN)) {
            return;
        }
        OfflinePlayer target = known(ctx, arg(ctx, 1)).orElse(null);
        if (target == null) {
            return;
        }
        double amount = 0;
        if (!action.equals("reset")) {
            amount = Math.floor(Numbers.parse(arg(ctx, 2)));
            if (Double.isNaN(amount) || amount < 0 || (amount == 0 && !action.equals("set"))) {
                msg(ctx, "shards.invalid-amount");
                return;
            }
        }
        boolean ok = switch (action) {
            case "give" -> shards.give(target.getUniqueId(), (long) amount);
            case "take" -> shards.take(target.getUniqueId(), (long) amount);
            case "set" -> {
                shards.store().set(target.getUniqueId(), amount);
                yield true;
            }
            default -> {
                shards.store().reset(target.getUniqueId());
                yield true;
            }
        };
        if (!ok) {
            msg(ctx, "shards.admin-failed", "player", target.getName());
            return;
        }
        msg(ctx, "shards.admin-success", "player", target.getName(),
                "amount", shards.format(shards.balance(target.getUniqueId())));
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            List<String> options = new ArrayList<>(List.of("pay"));
            if (ctx.getCommandSender().hasPermission(ADMIN)) {
                options.addAll(List.of("give", "take", "set", "reset"));
            }
            options.addAll(onlineNames(""));
            return filter(options, arg(ctx, 0));
        }
        if (argCount(ctx) == 2) {
            return onlineNames(arg(ctx, 1));
        }
        return List.of();
    }
}
