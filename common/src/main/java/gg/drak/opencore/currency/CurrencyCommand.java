package gg.drak.opencore.currency;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.economy.BalanceStore;
import gg.drak.opencore.util.Numbers;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Supplier;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

/**
 * {@code /<name> (target)}, {@code /<name> <target> get} and, with the admin permission,
 * {@code /<name> <target> <add|set|remove> <amount>} for a whole-number currency that
 * players cannot send to each other: gems, shards, vote credits and karma. Messages live
 * under {@code <messages>.} in messages.yml.
 */
public final class CurrencyCommand extends OcCommand {
    private final Account account;
    private final String messages;
    private final String admin;

    public CurrencyCommand(String name, String feature, Supplier<BalanceStore> store, String messages, String admin) {
        this(name, feature, new Account() {
            @Override
            public double get(UUID uuid) {
                return store.get().get(uuid);
            }

            @Override
            public boolean deposit(UUID uuid, double amount) {
                return store.get().deposit(uuid, amount);
            }

            @Override
            public boolean withdraw(UUID uuid, double amount) {
                return store.get().withdraw(uuid, amount);
            }

            @Override
            public void set(UUID uuid, double amount) {
                store.get().set(uuid, amount);
            }
        }, messages, admin);
    }

    public CurrencyCommand(String name, String feature, Account account, String messages, String admin) {
        super(name, feature);
        this.account = account;
        this.messages = messages;
        this.admin = admin;
    }

    /** The balances a {@link CurrencyCommand} reads and changes. */
    public interface Account {
        double get(UUID uuid);

        boolean deposit(UUID uuid, double amount);

        /** Fails, changing nothing, when the player has less than {@code amount}. */
        boolean withdraw(UUID uuid, double amount);

        void set(UUID uuid, double amount);

        default String format(double amount) {
            return Numbers.compact(amount);
        }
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
            case "add" -> account.deposit(target.getUniqueId(), amount);
            case "remove" -> account.withdraw(target.getUniqueId(), amount);
            default -> {
                account.set(target.getUniqueId(), amount);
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
        return account.format(account.get(player.getUniqueId()));
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            return onlineNames(arg(ctx, 0));
        }
        if (argCount(ctx) == 2) {
            List<String> options = new ArrayList<>(List.of("get"));
            if (PermissionHelper.has(ctx.getCommandSender(), admin)) {
                options.addAll(List.of("add", "set", "remove"));
            }
            return filter(options, arg(ctx, 1));
        }
        return List.of();
    }
}
