package gg.drak.opendonut.economy;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.settings.Setting;
import gg.drak.opendonut.util.Numbers;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/** {@code /pay <player> <amount>} */
final class PayCommand extends OdCommand {
    private final EconomyModule economy;

    PayCommand(DonutSMPCore plugin, EconomyModule economy) {
        super(plugin, "pay", "economy");
        this.economy = economy;
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        if (!economy.available()) {
            msg(ctx, "economy.unavailable");
            return;
        }
        if (argCount(ctx) < 2) {
            msg(ctx, "economy.usage-pay");
            return;
        }
        OfflinePlayer target = known(ctx, arg(ctx, 0)).orElse(null);
        if (target == null) {
            return;
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            msg(ctx, "economy.pay-self");
            return;
        }
        double amount = Numbers.parsePositive(arg(ctx, 1));
        if (Double.isNaN(amount) || amount < 0.01) {
            msg(ctx, "economy.invalid-amount");
            return;
        }
        Player online = target.getPlayer();
        if (online != null && !plugin.playerSettings().is(online, Setting.PAYMENTS)) {
            msg(ctx, "economy.payments-disabled", "player", target.getName());
            return;
        }
        if (!economy.transfer(player, target, amount)) {
            msg(ctx, "economy.insufficient");
            return;
        }
        String formatted = economy.format(amount);
        msg(ctx, "economy.pay-success", "player", target.getName(), "amount", formatted);
        if (online != null && plugin.playerSettings().is(online, Setting.PAY_ALERTS)) {
            msg(online, "economy.pay-received", "player", player.getName(), "amount", formatted);
        }
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
    }
}
