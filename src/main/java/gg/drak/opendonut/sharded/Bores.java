package gg.drak.opendonut.sharded;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.util.Text;
import java.util.ArrayList;
import java.util.List;
import lombok.experimental.UtilityClass;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * Bore tool uses ({@code bore.max-uses} in config.yml). Each 3x3 break spends one use, and
 * at 0 the tool becomes a plain netherite pickaxe or shovel. A bore without stored uses
 * counts as having all of them.
 *
 * <p>The bore's own lore lines sit below any {@link CustomEnchant} lines, and each side
 * rewrites only its own lines.
 */
@UtilityClass
public class Bores {
    private static final NamespacedKey USES = new NamespacedKey(OpenDonut.getInstance(), "bore_uses");
    private static final String USES_PREFIX = "Uses left: ";

    public static int maxUses() {
        return Math.max(1, OpenDonut.getInstance().getConf().integer("bore.max-uses", 1000));
    }

    public static int uses(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return 0;
        }
        int max = maxUses();
        return Math.max(0, Math.min(max, item.getItemMeta().getPersistentDataContainer().getOrDefault(USES, PersistentDataType.INTEGER, max)));
    }

    public static void setUses(ItemStack item, int uses) {
        ShardedItem sharded = ShardedItem.of(item);
        if (sharded == null || !sharded.isBore()) {
            return;
        }
        int max = maxUses();
        int value = Math.max(0, Math.min(max, uses));
        item.editMeta(meta -> {
            meta.getPersistentDataContainer().set(USES, PersistentDataType.INTEGER, value);
            List<Component> lore = withoutOwnLines(meta.lore(), sharded);
            lore.add(Text.item("#FFFFFF" + description(sharded)));
            lore.add(Text.item("#AAAAAA" + USES_PREFIX + "#FFFFFF" + value + "#AAAAAA/" + max));
            meta.lore(lore);
        });
    }

    /** Takes the bore data and lore lines off {@code item}, keeping any enchant lines. */
    static void clear(ItemStack item, ShardedItem sharded) {
        item.editMeta(meta -> {
            meta.getPersistentDataContainer().remove(USES);
            List<Component> lore = withoutOwnLines(meta.lore(), sharded);
            meta.lore(lore.isEmpty() ? null : lore);
        });
    }

    private static String description(ShardedItem sharded) {
        return sharded == ShardedItem.BORE_SHOVEL ? "Digs a 3x3 area facing you." : "Breaks a 3x3 area facing you.";
    }

    private static List<Component> withoutOwnLines(List<Component> lore, ShardedItem sharded) {
        List<Component> kept = new ArrayList<>();
        if (lore == null) {
            return kept;
        }
        String description = description(sharded);
        for (Component line : lore) {
            String plain = Text.plain(line);
            if (!plain.equals(description) && !plain.startsWith(USES_PREFIX)) {
                kept.add(line);
            }
        }
        return kept;
    }
}
