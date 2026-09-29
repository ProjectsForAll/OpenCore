package gg.drak.opendonut.economy;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import org.bukkit.command.CommandSender;

/** {@code /baltop (page)} — the richest players, in chat. */
final class BaltopCommand extends OdCommand {
    private final EconomyModule economy;

    BaltopCommand(DonutSMPCore plugin, EconomyModule economy) {
        super(plugin, "baltop", "economy");
        this.economy = economy;
    }

    @Override
    protected void execute(CommandContext ctx) {
        if (!economy.rankable()) {
            msg(ctx, "economy.baltop-unavailable");
            return;
        }
        int size = Math.max(1, plugin.conf().integer("economy.baltop-size", 10));
        int page = Math.max(1, ctx.getIntArg(0).orElse(1));
        CommandSender sender = ctx.getCommandSender();
        plugin.database().supply(() -> economy.top(size, (page - 1) * size)).thenAccept(entries -> {
            msg(sender, "economy.baltop-header", "page", page);
            if (entries.isEmpty()) {
                msg(sender, "economy.baltop-empty");
                return;
            }
            int rank = (page - 1) * size;
            for (BalanceStore.Entry entry : entries) {
                rank++;
                msg(sender, "economy.baltop-entry", "rank", rank,
                        "player", entry.name() == null ? "?" : entry.name(),
                        "amount", economy.format(entry.balance()));
            }
        });
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        return List.of();
    }
}
