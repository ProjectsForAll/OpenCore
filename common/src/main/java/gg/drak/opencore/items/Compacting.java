package gg.drak.opencore.items;

import gg.drak.opencore.util.Compat;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Turns nine of an item into its compact form and back, for {@code /compact} and
 * {@code /uncompact}. Only recipes that vanilla crafts in both directions are used, so
 * nothing is lost either way, and only plain items count: anything renamed, enchanted or
 * otherwise carrying item data is left alone.
 */
final class Compacting {
    private static final int RATIO = 9;

    /** Smaller forms come first, so nuggets turned into ingots go on to become blocks. */
    private static final List<Pair> PAIRS = pairs(
            "IRON_NUGGET", "IRON_INGOT",
            "GOLD_NUGGET", "GOLD_INGOT",
            "COPPER_NUGGET", "COPPER_INGOT",
            "IRON_INGOT", "IRON_BLOCK",
            "GOLD_INGOT", "GOLD_BLOCK",
            "COPPER_INGOT", "COPPER_BLOCK",
            "NETHERITE_INGOT", "NETHERITE_BLOCK",
            "RAW_IRON", "RAW_IRON_BLOCK",
            "RAW_GOLD", "RAW_GOLD_BLOCK",
            "RAW_COPPER", "RAW_COPPER_BLOCK",
            "COAL", "COAL_BLOCK",
            "REDSTONE", "REDSTONE_BLOCK",
            "LAPIS_LAZULI", "LAPIS_BLOCK",
            "DIAMOND", "DIAMOND_BLOCK",
            "EMERALD", "EMERALD_BLOCK",
            "SLIME_BALL", "SLIME_BLOCK",
            "WHEAT", "HAY_BLOCK",
            "DRIED_KELP", "DRIED_KELP_BLOCK",
            "BONE_MEAL", "BONE_BLOCK",
            "RESIN_CLUMP", "RESIN_BLOCK");

    private Compacting() {
    }

    private record Pair(Material small, Material large) {
    }

    enum Result { DONE, NOTHING, NO_SPACE }

    /** Pairs of names, skipping those the running server version does not have. */
    private static List<Pair> pairs(String... names) {
        List<Pair> out = new ArrayList<>();
        for (int i = 0; i < names.length; i += 2) {
            Material small = Material.matchMaterial(names[i]);
            Material large = Material.matchMaterial(names[i + 1]);
            if (small != null && large != null) {
                out.add(new Pair(small, large));
            }
        }
        return List.copyOf(out);
    }

    /** Compacts everything in the main inventory and hotbar. */
    static Result compact(Player player) {
        ItemStack[] contents = copy(player.getInventory().getStorageContents());
        boolean changed = false;
        boolean blocked = false;
        for (Pair pair : PAIRS) {
            ItemStack small = new ItemStack(pair.small());
            int possible = count(contents, small) / RATIO;
            for (int crafts = possible; crafts > 0; crafts--) {
                ItemStack[] attempt = copy(contents);
                remove(attempt, small, crafts * RATIO);
                if (add(attempt, new ItemStack(pair.large()), crafts)) {
                    contents = attempt;
                    changed = true;
                    break;
                }
            }
            blocked |= count(contents, small) >= RATIO;
        }
        if (!changed) {
            return blocked ? Result.NO_SPACE : Result.NOTHING;
        }
        player.getInventory().setStorageContents(contents);
        return Result.DONE;
    }

    /** Splits as much of the held stack as fits, by one step: a block gives ingots, an ingot nuggets. */
    static Result uncompact(Player player) {
        int slot = player.getInventory().getHeldItemSlot();
        ItemStack[] contents = copy(player.getInventory().getStorageContents());
        ItemStack held = contents[slot];
        if (Compat.isEmpty(held)) {
            return Result.NOTHING;
        }
        for (Pair pair : PAIRS) {
            if (!held.isSimilar(new ItemStack(pair.large()))) {
                continue;
            }
            for (int splits = held.getAmount(); splits > 0; splits--) {
                ItemStack[] attempt = copy(contents);
                take(attempt, slot, splits);
                if (add(attempt, new ItemStack(pair.small()), splits * RATIO)) {
                    player.getInventory().setStorageContents(attempt);
                    return Result.DONE;
                }
            }
            return Result.NO_SPACE;
        }
        return Result.NOTHING;
    }

    private static ItemStack[] copy(ItemStack[] contents) {
        ItemStack[] out = new ItemStack[contents.length];
        for (int i = 0; i < contents.length; i++) {
            out[i] = contents[i] == null ? null : contents[i].clone();
        }
        return out;
    }

    private static int count(ItemStack[] contents, ItemStack type) {
        int total = 0;
        for (ItemStack item : contents) {
            if (type.isSimilar(item)) {
                total += item.getAmount();
            }
        }
        return total;
    }

    private static void remove(ItemStack[] contents, ItemStack type, int amount) {
        for (int i = 0; i < contents.length && amount > 0; i++) {
            if (type.isSimilar(contents[i])) {
                int taken = Math.min(amount, contents[i].getAmount());
                take(contents, i, taken);
                amount -= taken;
            }
        }
    }

    private static void take(ItemStack[] contents, int slot, int amount) {
        int left = contents[slot].getAmount() - amount;
        if (left <= 0) {
            contents[slot] = null;
        } else {
            contents[slot].setAmount(left);
        }
    }

    /** Adds {@code amount} of {@code type}, topping up stacks before using empty slots; false if it does not all fit. */
    private static boolean add(ItemStack[] contents, ItemStack type, int amount) {
        int max = type.getMaxStackSize();
        for (ItemStack item : contents) {
            if (amount > 0 && type.isSimilar(item) && item.getAmount() < max) {
                int added = Math.min(amount, max - item.getAmount());
                item.setAmount(item.getAmount() + added);
                amount -= added;
            }
        }
        for (int i = 0; i < contents.length && amount > 0; i++) {
            if (contents[i] == null || Compat.isEmpty(contents[i])) {
                ItemStack stack = type.clone();
                stack.setAmount(Math.min(amount, max));
                contents[i] = stack;
                amount -= stack.getAmount();
            }
        }
        return amount <= 0;
    }
}
