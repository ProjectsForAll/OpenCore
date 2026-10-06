package gg.drak.opendonut.orders;

import gg.drak.opendonut.OpenDonutEssentials;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.util.Numbers;
import host.plas.bou.commands.CommandContext;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /order (create <amount> <price each> (item)|mine)}. With no arguments it opens
 * every open order; {@code create} posts an order for the named item, or for exactly the
 * item in hand (enchantments, potion type and all) when no item is named.
 */
final class OrderCommand extends OdCommand {
    OrderCommand() {
        super("order", "orders");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        if (argCount(ctx) == 0) {
            OrderMenus.openBrowse(player);
            return;
        }
        switch (arg(ctx, 0).toLowerCase(Locale.ROOT)) {
            case "mine", "yours" -> OrderMenus.openMine(player);
            case "create", "new" -> create(ctx, player);
            default -> msg(player, "orders.usage");
        }
    }

    private void create(CommandContext ctx, Player player) {
        if (argCount(ctx) == 1) {
            OrderMenus.startCreate(player);
            return;
        }
        if (argCount(ctx) < 3) {
            msg(player, "orders.usage");
            return;
        }
        double amount = Numbers.parse(arg(ctx, 1));
        double price = Numbers.parse(arg(ctx, 2));
        if (Double.isNaN(amount) || amount < 1 || amount != Math.floor(amount) || amount > Integer.MAX_VALUE) {
            msg(player, "orders.bad-amount", "max", Numbers.grouped(plugin.getConf().integer("orders.max-amount", 100_000)));
            return;
        }
        if (Double.isNaN(price)) {
            msg(player, "orders.bad-price", "min", Numbers.money(plugin.getConf().decimal("orders.min-price-each", 1.0D)));
            return;
        }
        ItemStack item;
        if (argCount(ctx) >= 4) {
            Material material = Material.matchMaterial(arg(ctx, 3));
            if (material == null || !material.isItem() || material.isAir()) {
                msg(player, "orders.no-match", "query", arg(ctx, 3));
                return;
            }
            item = new ItemStack(material);
        } else {
            item = player.getInventory().getItemInMainHand();
        }
        OpenDonutEssentials.get().getOrders().create(player, item, (int) amount, price);
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            return filter(List.of("create", "mine"), arg(ctx, 0));
        }
        if (!arg(ctx, 0).equalsIgnoreCase("create")) {
            return List.of();
        }
        return switch (argCount(ctx)) {
            case 2 -> filter(List.of("64", "256", "1000"), arg(ctx, 1));
            case 3 -> filter(List.of("10", "100", "1k"), arg(ctx, 2));
            case 4 -> filter(Arrays.stream(Material.values())
                    .filter(material -> material.isItem() && !material.isAir())
                    .map(material -> material.name().toLowerCase(Locale.ROOT)).toList(), arg(ctx, 3));
            default -> List.of();
        };
    }
}
