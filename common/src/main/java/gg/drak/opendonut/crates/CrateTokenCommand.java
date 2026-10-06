package gg.drak.opendonut.crates;

import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.economy.BalanceStore;
import gg.drak.opendonut.util.Numbers;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import java.util.Locale;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * {@code /cratetoken <play|shard> <add|remove|get> (<amount> (player)|<player> (amount))}:
 * shows or changes a player's playtime or sharded crate tokens. The player defaults to the
 * sender, and the amount and player may come in either order.
 */
final class CrateTokenCommand extends OdCommand {
    private static final List<String> TYPES = List.of("play", "shard");

    CrateTokenCommand() {
        super("cratetoken", "crates");
    }

    @Override
    protected void execute(CommandContext ctx) {
        if (argCount(ctx) < 2) {
            msg(ctx, "crates.token-usage");
            return;
        }
        CrateType type = CrateType.byName(arg(ctx, 0));
        if (type == null || type == CrateType.VOTE) {
            msg(ctx, "crates.token-unknown-type", "type", arg(ctx, 0));
            return;
        }
        String action = arg(ctx, 1).toLowerCase(Locale.ROOT);
        if (!List.of("add", "remove", "get").contains(action)) {
            msg(ctx, "crates.token-usage");
            return;
        }
        String playerArg = null;
        String amountArg = null;
        for (int index = 2; index < Math.min(argCount(ctx), 4); index++) {
            String value = arg(ctx, index);
            if (amountArg == null && !Double.isNaN(Numbers.parse(value))) {
                amountArg = value;
            } else if (playerArg == null) {
                playerArg = value;
            }
        }
        OfflinePlayer target;
        if (playerArg != null) {
            target = known(ctx, playerArg).orElse(null);
        } else {
            target = player(ctx);
        }
        if (target == null) {
            return;
        }
        BalanceStore store = type.store();
        CratesModule crates = plugin.getCrates();
        if (action.equals("get")) {
            msg(ctx, "crates.token-balance", "player", target.getName(),
                    "tokens", Numbers.compact(store.get(target.getUniqueId())), "currency", crates.currency(type));
            return;
        }
        double amount = amountArg == null ? Double.NaN : Math.floor(Numbers.parse(amountArg));
        if (Double.isNaN(amount) || amount <= 0) {
            msg(ctx, "crates.token-invalid-amount");
            return;
        }
        boolean ok = action.equals("add")
                ? store.deposit(target.getUniqueId(), amount)
                : store.withdraw(target.getUniqueId(), amount);
        if (!ok) {
            msg(ctx, "crates.token-failed", "player", target.getName(), "currency", crates.currency(type));
            return;
        }
        msg(ctx, "crates.token-updated", "player", target.getName(),
                "tokens", Numbers.compact(store.get(target.getUniqueId())), "currency", crates.currency(type));
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return switch (argCount(ctx)) {
            case 1 -> filter(TYPES, arg(ctx, 0));
            case 2 -> filter(List.of("add", "remove", "get"), arg(ctx, 1));
            case 3 -> arg(ctx, 1).equalsIgnoreCase("get") ? onlineNames(arg(ctx, 2)) : List.of();
            case 4 -> arg(ctx, 1).equalsIgnoreCase("get") ? List.of() : onlineNames(arg(ctx, 3));
            default -> List.of();
        };
    }
}
