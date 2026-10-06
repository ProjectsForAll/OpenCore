package gg.drak.opendonut.sharded;

import gg.drak.opendonut.command.OdCommand;
import host.plas.bou.commands.CommandContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /customenchant <custom-enchantment> <get|apply|remove> (level)}: get a book of the
 * enchant, or apply it to / remove it from the item in hand. The level defaults to 1.
 */
final class CustomEnchantCommand extends OdCommand {
    CustomEnchantCommand() {
        super("customenchant");
    }

    @Override
    protected void execute(CommandContext ctx) {
        Player player = player(ctx);
        if (player == null) {
            return;
        }
        if (argCount(ctx) < 2) {
            msg(player, "customenchant.usage");
            return;
        }
        CustomEnchant enchant = CustomEnchant.byId(arg(ctx, 0));
        if (enchant == null) {
            msg(player, "customenchant.unknown", "enchant", arg(ctx, 0), "options", String.join(", ", ids()));
            return;
        }
        int level = argCount(ctx) >= 3 ? ctx.getIntArg(2).orElse(-1) : 1;
        if (level < 1 || level > enchant.getMaxLevel()) {
            msg(player, "customenchant.bad-level", "enchant", enchant.getLabel(), "max", enchant.getMaxLevel());
            return;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        switch (arg(ctx, 1).toLowerCase(Locale.ROOT)) {
            case "get" -> {
                for (ItemStack overflow : player.getInventory().addItem(enchant.createBook(level)).values()) {
                    player.getWorld().dropItemNaturally(player.getLocation(), overflow);
                }
                msg(player, "customenchant.given", "enchant", enchant.label(level));
            }
            case "apply" -> {
                if (!enchant.canApply(hand)) {
                    msg(player, "customenchant.cannot-apply", "enchant", enchant.getLabel());
                    return;
                }
                enchant.apply(hand, level);
                msg(player, "customenchant.applied", "enchant", enchant.label(level));
            }
            case "remove" -> {
                if (enchant.level(hand) <= 0) {
                    msg(player, "customenchant.not-present", "enchant", enchant.getLabel());
                    return;
                }
                enchant.remove(hand);
                msg(player, "customenchant.removed", "enchant", enchant.getLabel());
            }
            default -> msg(player, "customenchant.usage");
        }
    }

    private static List<String> ids() {
        return Arrays.stream(CustomEnchant.values()).map(CustomEnchant::id).toList();
    }

    @Override
    protected List<String> complete(CommandContext ctx) {
        if (argCount(ctx) == 1) {
            return filter(ids(), arg(ctx, 0));
        }
        if (argCount(ctx) == 2) {
            return filter(List.of("get", "apply", "remove"), arg(ctx, 1));
        }
        CustomEnchant enchant = CustomEnchant.byId(arg(ctx, 0));
        if (argCount(ctx) == 3 && enchant != null && !arg(ctx, 1).equalsIgnoreCase("remove")) {
            List<String> levels = new ArrayList<>();
            for (int level = 1; level <= enchant.getMaxLevel(); level++) {
                levels.add(String.valueOf(level));
            }
            return filter(levels, arg(ctx, 2));
        }
        return List.of();
    }
}
