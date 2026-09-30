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
 * The custom enchants a sharded book puts on a tool. Each is stored in the tool's
 * persistent data and shown as a lore line at the top of the tool's lore; the lore lines
 * are rebuilt from the data whenever it changes, so they never drift from it.
 */
@UtilityClass
public class ToolEnchants {
    public static final int VEINMINER_USES = 1000;
    private static final NamespacedKey VEINMINER = new NamespacedKey(OpenDonut.getInstance(), "veinminer_uses");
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

    public static boolean hasReplanting(ItemStack tool) {
        return tool != null && tool.hasItemMeta()
                && tool.getItemMeta().getPersistentDataContainer().has(REPLANTING, PersistentDataType.BYTE);
    }

    /** Sets the veinminer uses left; 0 or less removes the enchant. */
    public static void setVeinminerUses(ItemStack tool, int uses) {
        tool.editMeta(meta -> {
            PersistentDataContainer data = meta.getPersistentDataContainer();
            if (uses > 0) {
                data.set(VEINMINER, PersistentDataType.INTEGER, uses);
            } else {
                data.remove(VEINMINER);
            }
            relore(meta);
        });
    }

    public static void addReplanting(ItemStack tool) {
        tool.editMeta(meta -> {
            meta.getPersistentDataContainer().set(REPLANTING, PersistentDataType.BYTE, (byte) 1);
            relore(meta);
        });
    }

    private static void relore(ItemMeta meta) {
        List<Component> lore = new ArrayList<>();
        PersistentDataContainer data = meta.getPersistentDataContainer();
        Integer uses = data.get(VEINMINER, PersistentDataType.INTEGER);
        if (uses != null && uses > 0) {
            lore.add(Text.item("#AAAAAA" + VEINMINER_LABEL + " #FFFFFF(" + uses + " uses left)"));
        }
        if (data.has(REPLANTING, PersistentDataType.BYTE)) {
            lore.add(Text.item("#AAAAAA" + REPLANTING_LABEL));
        }
        if (meta.lore() != null) {
            for (Component line : meta.lore()) {
                String plain = Text.plain(line);
                if (!plain.startsWith(VEINMINER_LABEL + " (") && !plain.equals(REPLANTING_LABEL)) {
                    lore.add(line);
                }
            }
        }
        meta.lore(lore.isEmpty() ? null : lore);
    }
}
