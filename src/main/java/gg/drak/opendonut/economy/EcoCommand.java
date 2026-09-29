package gg.drak.opendonut.economy;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.util.Numbers;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import java.util.Locale;
import org.bukkit.OfflinePlayer;

/** {@code /eco <give|take|set|reset> <player> (amount)} */
final class EcoCommand extends OdCommand {
    private final EconomyModule economy;

    EcoCommand(DonutSMPCore plugin, EconomyModule economy) {
        super(plugin, "eco", "economy");
        this.economy = economy;
    }

    @Override
    protected void execute(CommandContext ctx) {
        if (!economy.available()) {
            msg(ctx, "economy.unavailable");
            return;
        }
        String action = arg(ctx, 0).toLowerCase(Locale.ROOT);
        if (argCount(ctx) < 2 || !List.of("give", "take", "set", "reset").contains(action)) {
            msg(ctx, "economy.usage-eco");
            return;
        }
        OfflinePlayer target = known(ctx, arg(ctx, 1)).orElse(null);
        if (target == null) {
            return;
        }
        double amount = 0;
        if (!action.equals("reset")) {
            amount = Numbers.parse(arg(ctx, 2));
            if (Double.isNaN(amount) || amount < 0 || (amount == 0 && !action.equals("set"))) {
                msg(ctx, "economy.invalid-amount");
                return;
            }
        }
        boolean ok = switch (action) {
            case "give" -> economy.deposit(target, amount);
            case "take" -> economy.withdraw(target, amount);
            case "set" -> {
                economy.set(target, amount);
                yield true;
            }
            default -> {
                economy.reset(target.getUniqueId());
                yield true;
            }
        };
        if (!ok) {
            msg(ctx, "economy.eco-failed", "player", target.getName());
            return;
        }
        msg(ctx, "economy.eco-success", "player", target.getName(), "amount", economy.format(economy.balance(target)));
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return switch (argCount(ctx)) {
            case 1 -> filter(List.of("give", "take", "set", "reset"), arg(ctx, 0));
            case 2 -> onlineNames(arg(ctx, 1));
            default -> List.of();
        };
    }
}
