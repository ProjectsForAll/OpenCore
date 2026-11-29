package gg.drak.opencore.bounty;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.OpenCoreEssentials;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.gui.PagedMenu;
import gg.drak.opencore.util.Numbers;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /bounty} opens the list of open bounties, {@code /bounty <player>} shows one,
 * {@code /bounty add <player> <amount>} places one, and staff with
 * {@code opencore.bounty.admin} can {@code /bounty remove <player>}.
 */
final class BountyCommand extends OcCommand {
    private final BountyModule bounties = OpenCoreEssentials.get().getBounties();

    BountyCommand() {
        super("bounty", "bounty");
    }

    @Override
    protected void execute(CommandContext ctx) {
        switch (arg(ctx, 0).toLowerCase(Locale.ROOT)) {
            case "" -> {
                Player player = player(ctx);
                if (player != null) {
                    new BountyMenu(player).open();
                }
            }
            case "add" -> add(ctx);
            case "remove" -> remove(ctx);
            default -> known(ctx, arg(ctx, 0)).ifPresent(target -> {
                double amount = bounties.amount(target.getUniqueId());
                if (amount <= 0) {
                    msg(ctx, "bounty.none", "player", target.getName());
                } else {
                    msg(ctx, "bounty.info", "player", target.getName(), "amount", plugin.getEconomy().format(amount));
                }
            });
        }
    }

    private void add(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        if (argCount(ctx) < 3) {
            msg(ctx, "bounty.usage");
            return;
        }
        OfflinePlayer target = known(ctx, arg(ctx, 1)).orElse(null);
        if (target == null) {
            return;
        }
        double amount = Numbers.parsePositive(arg(ctx, 2));
        if (Double.isNaN(amount) || amount < 0.01) {
            msg(ctx, "bounty.invalid-amount");
            return;
        }
        switch (bounties.place(player, target, amount)) {
            case SELF -> msg(ctx, "bounty.self");
            case NO_ECONOMY -> msg(ctx, "bounty.no-economy");
            case INSUFFICIENT -> msg(ctx, "bounty.insufficient");
            case PLACED -> msg(ctx, "bounty.placed", "target", target.getName(), "amount", plugin.getEconomy().format(amount),
                    "total", plugin.getEconomy().format(bounties.amount(target.getUniqueId())));
        }
    }

    private void remove(CommandContext ctx) {
        if (!permitted(ctx, BountyModule.ADMIN)) {
            return;
        }
        if (argCount(ctx) < 2) {
            msg(ctx, "bounty.usage");
            return;
        }
        known(ctx, arg(ctx, 1)).ifPresent(target -> {
            if (bounties.remove(target.getUniqueId()) == null) {
                msg(ctx, "bounty.none", "player", target.getName());
            } else {
                msg(ctx, "bounty.removed", "player", target.getName());
            }
        });
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            List<String> options = new ArrayList<>(List.of("add"));
            if (PermissionHelper.has(ctx.getCommandSender(), BountyModule.ADMIN)) {
                options.add("remove");
            }
            List<String> out = new ArrayList<>(filter(options, arg(ctx, 0)));
            out.addAll(onlineNames(arg(ctx, 0)));
            return out;
        }
        if (argCount(ctx) == 2 && (arg(ctx, 0).equalsIgnoreCase("add") || arg(ctx, 0).equalsIgnoreCase("remove"))) {
            return onlineNames(arg(ctx, 1));
        }
        return List.of();
    }

    /** Open bounties as the targets' heads, largest pot first. */
    private final class BountyMenu extends PagedMenu<BountyModule.Bounty> {
        BountyMenu(Player player) {
            super(player, plugin.getMessages().raw("bounty.menu-title"), 6);
        }

        @Override
        protected List<BountyModule.Bounty> entries() {
            return bounties.top();
        }

        @Override
        protected int[] contentSlots() {
            return innerSlots(6);
        }

        @Override
        protected ItemStack render(BountyModule.Bounty bounty) {
            return Items.head(bounty.target(), bounty.name())
                    .name(Lang.text("menus.bounty.head", "player", bounty.name()))
                    .lore(plugin.getMessages().lines("bounty.menu-lore", "amount", plugin.getEconomy().format(bounty.amount())))
                    .build();
        }

        @Override
        protected void onClick(BountyModule.Bounty bounty, InventoryClickEvent event) {
        }

        @Override
        protected void drawChrome() {
            if (bounties.top().isEmpty()) {
                set(22, Items.of(Material.BARRIER).name(plugin.getMessages().raw("bounty.menu-empty")).build());
            }
        }
    }
}
