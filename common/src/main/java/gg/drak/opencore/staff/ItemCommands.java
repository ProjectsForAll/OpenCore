package gg.drak.opencore.staff;

import gg.drak.opencore.util.Compat;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.items.ItemCatalog;
import host.plas.bou.commands.CommandContext;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** {@code /i}, {@code /give}, {@code /hat} and {@code /head}. */
@UtilityClass
class ItemCommands {
    private static final int MAX_AMOUNT = 2304;

    /** What {@code /i} and {@code /give} share: the cached item list and handing items over. */
    private abstract static class ItemGiver extends StaffCommand {
        ItemGiver(String name) {
            super(name);
        }

        /** The item named {@code name}, telling the sender when there is none. */
        protected Material item(CommandContext ctx, String name) {
            Material material = ItemCatalog.find(name);
            if (material == null) {
                msg(ctx, "staff.item-unknown", "item", name);
            }
            return material;
        }

        protected void give(CommandContext ctx, Target target, Material material, int amount) {
            Player player = target.online();
            int maxStack = Math.max(1, material.getMaxStackSize());
            int remaining = amount;
            while (remaining > 0) {
                int stack = Math.min(remaining, maxStack);
                player.getInventory().addItem(new ItemStack(material, stack))
                        .values().forEach(left -> player.getWorld().dropItem(player.getLocation(), left));
                remaining -= stack;
            }
            report(ctx, target, "item", "amount", amount, "item", ItemCatalog.id(material));
        }

        /** Suggests from the cached list and looks the items up again for next time. */
        protected static List<String> completeItem(String typed) {
            List<String> items = ItemCatalog.complete(typed);
            ItemCatalog.refresh();
            return items;
        }

        protected static List<String> completeAmount(String typed) {
            return filter(List.of("1", "16", "32", "64"), typed);
        }

        /** Off, as BOU would drop modded items matched by the part after their namespace. */
        @Override
        public boolean alwaysProcessTabCompletes() {
            return false;
        }
    }

    /** {@code /i <item> (amount) (player)} */
    static final class Item extends ItemGiver {
        Item() {
            super("i");
        }

        @Override
        protected void execute(CommandContext ctx) {
            ItemCatalog.refresh();
            if (argCount(ctx) < 1) {
                msg(ctx, "staff.item-usage");
                return;
            }
            Material material = item(ctx, arg(ctx, 0));
            if (material == null) {
                return;
            }
            int amount = 1;
            int playerIndex = 1;
            if (argCount(ctx) >= 2) {
                int parsed = ctx.getIntArg(1).orElse(-1);
                if (parsed >= 1) {
                    amount = Math.min(parsed, MAX_AMOUNT);
                    playerIndex = 2;
                }
            }
            Target target = target(ctx, playerIndex, false);
            if (target != null) {
                give(ctx, target, material, amount);
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return switch (argCount(ctx)) {
                case 1 -> completeItem(arg(ctx, 0));
                case 2 -> completeAmount(arg(ctx, 1));
                default -> playerCompletion(ctx, 2);
            };
        }
    }

    /**
     * {@code /give <player> <item> (amount)}. Target selectors and item data
     * ({@code stone[...]}, {@code stone{...}}) are passed on to Minecraft's own command.
     */
    static final class Give extends ItemGiver {
        Give() {
            super("give");
        }

        @Override
        protected void execute(CommandContext ctx) {
            ItemCatalog.refresh();
            if (argCount(ctx) < 2) {
                msg(ctx, "staff.give-usage");
                return;
            }
            String name = arg(ctx, 0);
            String item = arg(ctx, 1);
            if (name.startsWith("@") || item.indexOf('[') >= 0 || item.indexOf('{') >= 0) {
                Bukkit.dispatchCommand(ctx.getCommandSender(), "minecraft:give " + joinFrom(ctx, 0));
                return;
            }
            int amount = argCount(ctx) == 2 ? 1 : ctx.getIntArg(2).orElse(-1);
            if (amount < 1 || argCount(ctx) > 3) {
                msg(ctx, "staff.give-usage");
                return;
            }
            Player player = online(ctx, name);
            if (player == null) {
                return;
            }
            Material material = item(ctx, item);
            if (material != null) {
                give(ctx, new Target(player, player), material, Math.min(amount, MAX_AMOUNT));
            }
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return switch (argCount(ctx)) {
                case 1 -> onlineNames(arg(ctx, 0));
                case 2 -> completeItem(arg(ctx, 1));
                case 3 -> completeAmount(arg(ctx, 2));
                default -> List.of();
            };
        }
    }

    /** {@code /hat (player)} — wear the held item, or that player's head. */
    static final class Hat extends StaffCommand {
        Hat() {
            super("hat");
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
                if (Compat.isEmpty(hand)) {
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
            if (helmet != null && !Compat.isEmpty(helmet)) {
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
        Head() {
            super("head");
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
