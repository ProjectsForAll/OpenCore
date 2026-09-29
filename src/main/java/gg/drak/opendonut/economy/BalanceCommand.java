package gg.drak.opendonut.economy;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/** {@code /balance (player)} */
final class BalanceCommand extends OdCommand {
    private final EconomyModule economy;

    BalanceCommand(DonutSMPCore plugin, EconomyModule economy) {
        super(plugin, "balance", "economy");
        this.economy = economy;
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
