package gg.drak.opendonut.sharded;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.util.Text;
import java.util.ArrayList;
import java.util.List;
import lombok.experimental.UtilityClass;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/**
 * Storage for the {@link CustomEnchant}s on a tool. Each is kept in the tool's persistent
 * data and shown as a lore line at the top of the tool's lore; the lore lines are rebuilt
 * from the data whenever it changes, so they never drift from it.
 */
@UtilityClass
public class ToolEnchants {
    /** Veinminer uses granted per level. */
    public static final int VEINMINER_USES_PER_LEVEL = 1000;
    private static final NamespacedKey VEINMINER = new NamespacedKey(OpenDonut.getInstance(), "veinminer_uses");
    private static final NamespacedKey VEINMINER_LEVEL = new NamespacedKey(OpenDonut.getInstance(), "veinminer_level");
    private static final NamespacedKey REPLANTING = new NamespacedKey(OpenDonut.getInstance(), "replanting");
    private static final String VEINMINER_LABEL = "Veinminer";
    private static final String REPLANTING_LABEL = "Replanting";

    public static boolean canTakeVeinminer(Material tool) {
        return Tag.ITEMS_AXES.isTagged(tool) || Tag.ITEMS_PICKAXES.isTagged(tool) || Tag.ITEMS_SHOVELS.isTagged(tool)
                || Tag.ITEMS_HOES.isTagged(tool) || tool == Material.SHEARS;
    }

    public static boolean canTakeReplanting(Material tool) {
        return Tag.ITEMS_HOES.isTagged(tool);
    }

    /** Veinminer uses left on the tool, or 0 when it has none. */
    public static int veinminerUses(ItemStack tool) {
        if (tool == null || !tool.hasItemMeta()) {
            return 0;
        }
        return tool.getItemMeta().getPersistentDataContainer().getOrDefault(VEINMINER, PersistentDataType.INTEGER, 0);
    }

    /** The veinminer level on the tool, or 0 when it has none. */
    public static int veinminerLevel(ItemStack tool) {
        if (veinminerUses(tool) <= 0) {
            return 0;
        }
        return tool.getItemMeta().getPersistentDataContainer().getOrDefault(VEINMINER_LEVEL, PersistentDataType.INTEGER, 1);
    }

    /** Puts veinminer at {@code level} on the tool with a full {@code level × 1000} uses. */
    public static void setVeinminer(ItemStack tool, int level) {
        tool.editMeta(meta -> {
            meta.getPersistentDataContainer().set(VEINMINER, PersistentDataType.INTEGER, level * VEINMINER_USES_PER_LEVEL);
            meta.getPersistentDataContainer().set(VEINMINER_LEVEL, PersistentDataType.INTEGER, level);
            relore(meta);
        });
    }

    /** Spends {@code used} veinminer uses; returns what is left, removing the enchant at 0. */
    public static int useVeinminer(ItemStack tool, int used) {
        int left = Math.max(0, veinminerUses(tool) - used);
        if (left == 0) {
            removeVeinminer(tool);
        } else {
            tool.editMeta(meta -> {
                meta.getPersistentDataContainer().set(VEINMINER, PersistentDataType.INTEGER, left);
                relore(meta);
            });
        }
        return left;
    }

    public static void removeVeinminer(ItemStack tool) {
        tool.editMeta(meta -> {
            meta.getPersistentDataContainer().remove(VEINMINER);
            meta.getPersistentDataContainer().remove(VEINMINER_LEVEL);
            relore(meta);
        });
    }

    public static boolean hasReplanting(ItemStack tool) {
        return tool != null && tool.hasItemMeta()
                && tool.getItemMeta().getPersistentDataContainer().has(REPLANTING, PersistentDataType.BYTE);
    }

    public static void addReplanting(ItemStack tool) {
        tool.editMeta(meta -> {
            meta.getPersistentDataContainer().set(REPLANTING, PersistentDataType.BYTE, (byte) 1);
            relore(meta);
        });
    }

    public static void removeReplanting(ItemStack tool) {
        tool.editMeta(meta -> {
            meta.getPersistentDataContainer().remove(REPLANTING);
            relore(meta);
        });
    }

    /** {@code I} to {@code X}, and the plain number beyond that. */
    public static String roman(int level) {
        String[] numerals = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
        return level >= 1 && level <= numerals.length ? numerals[level - 1] : String.valueOf(level);
    }

    private static void relore(ItemMeta meta) {
        List<Component> lore = new ArrayList<>();
        PersistentDataContainer data = meta.getPersistentDataContainer();
        Integer uses = data.get(VEINMINER, PersistentDataType.INTEGER);
        if (uses != null && uses > 0) {
            int level = data.getOrDefault(VEINMINER_LEVEL, PersistentDataType.INTEGER, 1);
            lore.add(Text.item("#AAAAAA" + VEINMINER_LABEL + " " + roman(level) + " #FFFFFF(" + uses + " uses left)"));
        }
        if (data.has(REPLANTING, PersistentDataType.BYTE)) {
            lore.add(Text.item("#AAAAAA" + REPLANTING_LABEL));
        }
        if (meta.lore() != null) {
            for (Component line : meta.lore()) {
                String plain = Text.plain(line);
                boolean veinminerLine = plain.startsWith(VEINMINER_LABEL + " ") && plain.endsWith(" uses left)");
                if (!veinminerLine && !plain.equals(REPLANTING_LABEL)) {
                    lore.add(line);
                }
            }
        }
        meta.lore(lore.isEmpty() ? null : lore);
    }
}
