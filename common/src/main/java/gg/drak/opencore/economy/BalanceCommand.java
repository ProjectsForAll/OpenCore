package gg.drak.opencore.economy;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import org.bukkit.entity.Player;

/** {@code /balance (player)} */
final class BalanceCommand extends OcCommand {
    private final EconomyModule economy = OpenCore.getInstance().getEconomy();

    BalanceCommand() {
        super("balance", "economy");
    }

    @Override
    protected void execute(CommandContext ctx) {
        if (!economy.available()) {
            msg(ctx, "economy.unavailable");
            return;
        }
        if (argCount(ctx) >= 1) {
            known(ctx, arg(ctx, 0)).ifPresent(target -> msg(ctx, "economy.balance-other",
                    "player", target.getName(), "amount", economy.format(economy.balance(target))));
            return;
        }
        Player player = player(ctx);
        if (player != null) {
            msg(ctx, "economy.balance", "amount", economy.format(economy.balance(player)));
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
    }
}
