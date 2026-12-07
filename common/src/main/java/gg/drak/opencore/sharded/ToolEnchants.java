package gg.drak.opencore.sharded;

import gg.drak.opencore.util.Compat;
import gg.drak.opencore.util.Text;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import lombok.experimental.UtilityClass;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/**
 * Storage for the {@link CustomEnchant}s on a tool. Each enchant keeps its uses left and its
 * level in the tool's persistent data and is shown as a lore line at the top of the tool's
 * lore; the lore lines are rebuilt from the data whenever it changes, so they never drift
 * from it. An enchant wears off when its uses run out. Stored uses never count for more
 * than the enchant's {@link CustomEnchant#maxUses(int)} at its level.
 */
@UtilityClass
public class ToolEnchants {
    /**
     * Labels of enchant lines that older tools may still carry: {@code Veinminer} is what
     * veinmining showed on tools already in the world.
     */
    private static final List<String> LEGACY_LABELS = List.of("Veinminer");

    public static boolean canTakeVeinmining(Material tool) {
        return Tag.ITEMS_AXES.isTagged(tool) || Tag.ITEMS_PICKAXES.isTagged(tool) || Tag.ITEMS_SHOVELS.isTagged(tool)
                || Tag.ITEMS_HOES.isTagged(tool) || tool == Material.SHEARS;
    }

    public static boolean canTakeReplanting(Material tool) {
        return Tag.ITEMS_HOES.isTagged(tool);
    }

    /** Uses of {@code enchant} left on the tool, or 0 when it does not have it. */
    public static int uses(ItemStack tool, CustomEnchant enchant) {
        if (tool == null || !tool.hasItemMeta()) {
            return 0;
        }
        return uses(tool.getItemMeta().getPersistentDataContainer(), enchant);
    }

    private static int uses(PersistentDataContainer data, CustomEnchant enchant) {
        if (enchant.getLegacyFlag() != null && data.has(enchant.getLegacyFlag(), PersistentDataType.BYTE)
                && !data.has(enchant.getUsesKey(), PersistentDataType.INTEGER)) {
            return enchant.maxUses(1);
        }
        int stored = data.getOrDefault(enchant.getUsesKey(), PersistentDataType.INTEGER, 0);
        int level = data.getOrDefault(enchant.getLevelKey(), PersistentDataType.INTEGER, 1);
        return Math.max(0, Math.min(stored, enchant.maxUses(level)));
    }

    /** The level of {@code enchant} on the tool, or 0 when it does not have it. */
    public static int level(ItemStack tool, CustomEnchant enchant) {
        if (uses(tool, enchant) <= 0) {
            return 0;
        }
        return tool.getItemMeta().getPersistentDataContainer().getOrDefault(enchant.getLevelKey(), PersistentDataType.INTEGER, 1);
    }

    /** Puts {@code enchant} at {@code level} on the tool with its full {@link CustomEnchant#maxUses(int)}. */
    public static void set(ItemStack tool, CustomEnchant enchant, int level) {
        edit(tool, meta -> {
            PersistentDataContainer data = meta.getPersistentDataContainer();
            data.set(enchant.getUsesKey(), PersistentDataType.INTEGER, enchant.maxUses(level));
            data.set(enchant.getLevelKey(), PersistentDataType.INTEGER, level);
            if (enchant.getLegacyFlag() != null) {
                data.remove(enchant.getLegacyFlag());
            }
            relore(meta);
        });
    }

    /** Spends {@code used} uses of {@code enchant}; returns what is left, removing the enchant at 0. */
    public static int use(ItemStack tool, CustomEnchant enchant, int used) {
        int level = level(tool, enchant);
        int left = Math.max(0, uses(tool, enchant) - used);
        if (left == 0) {
            remove(tool, enchant);
        } else {
            edit(tool, meta -> {
                PersistentDataContainer data = meta.getPersistentDataContainer();
                data.set(enchant.getUsesKey(), PersistentDataType.INTEGER, left);
                data.set(enchant.getLevelKey(), PersistentDataType.INTEGER, level);
                if (enchant.getLegacyFlag() != null) {
                    data.remove(enchant.getLegacyFlag());
                }
                relore(meta);
            });
        }
        return left;
    }

    public static void remove(ItemStack tool, CustomEnchant enchant) {
        edit(tool, meta -> {
            PersistentDataContainer data = meta.getPersistentDataContainer();
            data.remove(enchant.getUsesKey());
            data.remove(enchant.getLevelKey());
            if (enchant.getLegacyFlag() != null) {
                data.remove(enchant.getLegacyFlag());
            }
            relore(meta);
        });
    }

    /** Whether the item carries any custom enchant data, current or legacy. */
    public static boolean hasData(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        PersistentDataContainer data = item.getItemMeta().getPersistentDataContainer();
        for (CustomEnchant enchant : CustomEnchant.values()) {
            if (data.has(enchant.getUsesKey(), PersistentDataType.INTEGER)
                    || (enchant.getLegacyFlag() != null && data.has(enchant.getLegacyFlag(), PersistentDataType.BYTE))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Brings the tool's enchant data and lines up to date: a legacy flag becomes level I with
     * full uses, stored uses above the level's maximum come down to it, and the enchant lines
     * are rebuilt with the current labels.
     */
    public static void refresh(ItemStack tool) {
        if (tool == null || !tool.hasItemMeta()) {
            return;
        }
        edit(tool, meta -> {
            PersistentDataContainer data = meta.getPersistentDataContainer();
            for (CustomEnchant enchant : CustomEnchant.values()) {
                if (enchant.getLegacyFlag() != null && data.has(enchant.getLegacyFlag(), PersistentDataType.BYTE)) {
                    if (!data.has(enchant.getUsesKey(), PersistentDataType.INTEGER)) {
                        data.set(enchant.getUsesKey(), PersistentDataType.INTEGER, enchant.maxUses(1));
                        data.set(enchant.getLevelKey(), PersistentDataType.INTEGER, 1);
                    }
                    data.remove(enchant.getLegacyFlag());
                }
                Integer stored = data.get(enchant.getUsesKey(), PersistentDataType.INTEGER);
                if (stored != null && stored > uses(data, enchant)) {
                    data.set(enchant.getUsesKey(), PersistentDataType.INTEGER, uses(data, enchant));
                }
            }
            relore(meta);
        });
    }

    /**
     * Edits the tool's meta for its custom enchant data and lines. The tool's vanilla enchants
     * are part of the same meta and must come through untouched, so any that are missing
     * afterwards are put back at the level they had.
     */
    private static void edit(ItemStack tool, Consumer<ItemMeta> editor) {
        Map<Enchantment, Integer> enchants = new HashMap<>(tool.getEnchantments());
        Compat.editMeta(tool, editor);
        Map<Enchantment, Integer> lost = new HashMap<>();
        enchants.forEach((enchantment, level) -> {
            if (tool.getEnchantmentLevel(enchantment) != level) {
                lost.put(enchantment, level);
            }
        });
        if (!lost.isEmpty()) {
            tool.addUnsafeEnchantments(lost);
        }
    }

    /** {@code I} to {@code X}, and the plain number beyond that. */
    public static String roman(int level) {
        String[] numerals = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return level >= 1 && level <= numerals.length ? numerals[level - 1] : String.valueOf(level);
    }

    private static void relore(ItemMeta meta) {
        List<String> lore = new ArrayList<>();
        PersistentDataContainer data = meta.getPersistentDataContainer();
        List<String> labels = new ArrayList<>(LEGACY_LABELS);
        for (CustomEnchant enchant : CustomEnchant.values()) {
            labels.add(enchant.getLabel());
            int uses = data.has(enchant.getUsesKey(), PersistentDataType.INTEGER) ? uses(data, enchant) : 0;
            if (uses > 0) {
                int level = data.getOrDefault(enchant.getLevelKey(), PersistentDataType.INTEGER, 1);
                lore.add(Text.itemLegacy("&#AAAAAA" + enchant.getLabel() + " " + roman(level) + " &#FFFFFF(" + uses + " uses left)"));
            }
        }
        if (meta.getLore() != null) {
            for (String line : meta.getLore()) {
                if (!isEnchantLine(Text.strip(line), labels)) {
                    lore.add(line);
                }
            }
        }
        meta.setLore(lore.isEmpty() ? null : lore);
    }

    /** An enchant line: {@code <label> <level> (<n> uses left)}, or the bare label that goes with a legacy flag. */
    private static boolean isEnchantLine(String plain, List<String> labels) {
        for (String label : labels) {
            if (plain.equals(label) || (plain.startsWith(label + " ") && plain.endsWith(" uses left)"))) {
                return true;
            }
        }
        return false;
    }
}
