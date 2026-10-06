package gg.drak.opendonut.currency;

import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.economy.BalanceStore;
import gg.drak.opendonut.util.Numbers;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * {@code /<name> (target)}, {@code /<name> <target> get} and, with the admin permission,
 * {@code /<name> <target> <add|set|remove> <amount>} for a whole-number currency that
 * players cannot send to each other. Messages live under {@code <messages>.} in messages.yml.
 */
final class CurrencyCommand extends OdCommand {
    private final Supplier<BalanceStore> store;
    private final String messages;
    private final String admin;

    CurrencyCommand(String name, String feature, Supplier<BalanceStore> store, String messages, String admin) {
        super(name, feature);
        this.store = store;
        this.messages = messages;
        this.admin = admin;
    }

    @Override
    protected void execute(CommandContext ctx) {
        if (argCount(ctx) == 0) {
            Player player = player(ctx);
            if (player != null) {
                msg(ctx, messages + ".balance", "amount", format(player));
            }
            return;
        }
        String action = argCount(ctx) >= 2 ? arg(ctx, 1).toLowerCase(Locale.ROOT) : "get";
        switch (action) {
            case "get" -> known(ctx, arg(ctx, 0)).ifPresent(target ->
                    msg(ctx, messages + ".balance-other", "player", target.getName(), "amount", format(target)));
            case "add", "set", "remove" -> change(ctx, action);
            default -> msg(ctx, messages + ".usage");
        }
    }

    private void change(CommandContext ctx, String action) {
        if (!permitted(ctx, admin)) {
            return;
        }
        OfflinePlayer target = known(ctx, arg(ctx, 0)).orElse(null);
        if (target == null) {
            return;
        }
        double amount = Math.floor(Numbers.parse(arg(ctx, 2)));
        if (Double.isNaN(amount) || amount < 0 || (amount == 0 && !action.equals("set"))) {
            msg(ctx, messages + ".invalid-amount");
            return;
        }
        boolean ok = switch (action) {
            case "add" -> store.get().deposit(target.getUniqueId(), amount);
            case "remove" -> store.get().withdraw(target.getUniqueId(), amount);
            default -> {
                store.get().set(target.getUniqueId(), amount);
                yield true;
            }
        };
        if (!ok) {
            msg(ctx, messages + ".admin-failed", "player", target.getName());
            return;
        }
        msg(ctx, messages + ".admin-success", "player", target.getName(), "amount", format(target));
    }

    private String format(OfflinePlayer player) {
        return Numbers.compact(store.get().get(player.getUniqueId()));
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            return onlineNames(arg(ctx, 0));
        }
        if (argCount(ctx) == 2) {
            List<String> options = new ArrayList<>(List.of("get"));
            if (ctx.getCommandSender().hasPermission(admin)) {
                options.addAll(List.of("add", "set", "remove"));
            }
            return filter(options, arg(ctx, 1));
        }
        return List.of();
    }
}
