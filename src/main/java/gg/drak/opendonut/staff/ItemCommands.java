package gg.drak.opendonut.staff;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.gui.Items;
import host.plas.bou.commands.CommandContext;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** {@code /i}, {@code /hat} and {@code /head}. */
final class ItemCommands {
    private ItemCommands() {
    }

    /** {@code /i <item> (amount) (player)} */
    static final class Give extends StaffCommand {
        Give(DonutSMPCore plugin, StaffModule staff) {
            super(plugin, staff, "i");
        }

        @Override
        protected void execute(CommandContext ctx) {
            if (argCount(ctx) < 1) {
                msg(ctx, "staff.item-usage");
                return;
            }
            Material material = Material.matchMaterial(arg(ctx, 0).toUpperCase(Locale.ROOT));
            if (material == null || !material.isItem() || material.isAir()) {
                msg(ctx, "staff.item-unknown", "item", arg(ctx, 0));
                return;
            }
            int amount = 1;
            int playerIndex = 1;
            if (argCount(ctx) >= 2) {
                int parsed = ctx.getIntArg(1).orElse(-1);
                if (parsed >= 1) {
                    amount = Math.min(parsed, 2304);
                    playerIndex = 2;
                }
            }
            Target target = target(ctx, playerIndex, false);
            if (target == null) {
                return;
            }
            int remaining = amount;
            while (remaining > 0) {
                int stack = Math.min(remaining, material.getMaxStackSize());
                target.online().getInventory().addItem(new ItemStack(material, stack))
                        .values().forEach(left -> target.online().getWorld().dropItem(target.online().getLocation(), left));
                remaining -= stack;
            }
            report(ctx, target, "item", "amount", amount, "item", material.name().toLowerCase(Locale.ROOT));
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) == 1) {
                String prefix = arg(ctx, 0).toLowerCase(Locale.ROOT);
                return Arrays.stream(Material.values()).filter(m -> m.isItem() && !m.isAir() && !m.isLegacy())
                        .map(m -> m.name().toLowerCase(Locale.ROOT)).filter(n -> n.startsWith(prefix)).limit(50).toList();
            }
            if (argCount(ctx) == 2) {
                return filter(List.of("1", "16", "32", "64"), arg(ctx, 1));
            }
            return playerCompletion(ctx, 2);
        }
    }

    /** {@code /hat (player)} — wear the held item, or that player's head. */
    static final class Hat extends StaffCommand {
        Hat(DonutSMPCore plugin, StaffModule staff) {
            super(plugin, staff, "hat");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            ItemStack helmet = player.getInventory().getHelmet();
            if (argCount(ctx) == 0) {
                ItemStack hand = player.getInventory().getItemInMainHand();
                if (hand.isEmpty()) {
                    msg(player, "staff.hat-empty");
                    return;
                }
                player.getInventory().setHelmet(hand);
                player.getInventory().setItemInMainHand(helmet);
                msg(player, "staff.hat-item");
                return;
            }
            OfflinePlayer owner = known(ctx, arg(ctx, 0)).orElse(null);
            if (owner == null) {
                return;
            }
            if (helmet != null && !helmet.isEmpty()) {
                player.getInventory().addItem(helmet).values().forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
            }
            player.getInventory().setHelmet(Items.head(owner).build());
            msg(player, owner.getUniqueId().equals(player.getUniqueId()) ? "staff.hat-self" : "staff.hat-other",
                    "player", owner.getName());
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
        }
    }

    /** {@code /head (player)} */
    static final class Head extends StaffCommand {
        Head(DonutSMPCore plugin, StaffModule staff) {
            super(plugin, staff, "head");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player == null) {
                return;
            }
            OfflinePlayer owner = argCount(ctx) == 0 ? player : known(ctx, arg(ctx, 0)).orElse(null);
            if (owner == null) {
                return;
            }
            player.getInventory().addItem(Items.head(owner).build())
                    .values().forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
            msg(player, owner.getUniqueId().equals(player.getUniqueId()) ? "staff.head-self" : "staff.head-other",
                    "player", owner.getName());
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
        }
    }
}
