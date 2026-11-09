package gg.drak.opendonut.sharded;

import gg.drak.opendonut.util.Compat;
import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.util.Text;
import java.util.ArrayList;
import java.util.List;
import lombok.experimental.UtilityClass;
import net.kyori.adventure.text.Component;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/**
 * Bore tool uses ({@code bore.uses} in config.yml). Each 3x3 break spends one use, and at 0
 * the tool becomes a plain netherite pickaxe or shovel. A bore without stored uses counts as
 * having all of them.
 *
 * <p>Each bore also stores the maximum its uses were counted against. When the configured
 * maximum differs, the uses already spent carry over: a bore at 980/1000 reads as 236/256.
 *
 * <p>The bore's own lore lines sit below any {@link CustomEnchant} lines, and each side
 * rewrites only its own lines.
 */
@UtilityClass
public class Bores {
    private static final NamespacedKey USES = new NamespacedKey(OpenDonut.getInstance(), "bore_uses");
    private static final NamespacedKey MAX = new NamespacedKey(OpenDonut.getInstance(), "bore_max_uses");
    /** The maximum that bores storing uses without {@link #MAX} were made with. */
    private static final int LEGACY_MAX = 1000;
    private static final String USES_PREFIX = "Uses left: ";

    public static int maxUses() {
        return Math.max(1, OpenDonut.getInstance().getConf().integer("bore.uses", 256));
    }

    public static int uses(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return 0;
        }
        int max = maxUses();
        PersistentDataContainer data = item.getItemMeta().getPersistentDataContainer();
        Integer stored = data.get(USES, PersistentDataType.INTEGER);
        if (stored == null) {
            return max;
        }
        int storedMax = data.getOrDefault(MAX, PersistentDataType.INTEGER, LEGACY_MAX);
        int used = Math.max(0, storedMax - stored);
        return Math.max(0, Math.min(max, max - used));
    }

    public static void setUses(ItemStack item, int uses) {
        ShardedItem sharded = ShardedItem.of(item);
        if (sharded == null || !sharded.isBore()) {
            return;
        }
        int max = maxUses();
        int value = Math.max(0, Math.min(max, uses));
        Compat.editMeta(item, meta -> {
            meta.getPersistentDataContainer().set(USES, PersistentDataType.INTEGER, value);
            meta.getPersistentDataContainer().set(MAX, PersistentDataType.INTEGER, max);
            List<String> lore = withoutOwnLines(meta.getLore(), sharded);
            lore.add(Text.itemLegacy("#FFFFFF" + description(sharded)));
            lore.add(Text.itemLegacy("#AAAAAA" + USES_PREFIX + "#FFFFFF" + value + "#AAAAAA/" + max));
            meta.setLore(lore);
        });
    }

    /** Takes the bore data and lore lines off {@code item}, keeping any enchant lines. */
    static void clear(ItemStack item, ShardedItem sharded) {
        Compat.editMeta(item, meta -> {
            meta.getPersistentDataContainer().remove(USES);
            meta.getPersistentDataContainer().remove(MAX);
            List<String> lore = withoutOwnLines(meta.getLore(), sharded);
            meta.setLore(lore.isEmpty() ? null : lore);
        });
    }

    private static String description(ShardedItem sharded) {
        return sharded == ShardedItem.BORE_SHOVEL ? "Digs a 3x3 area facing you." : "Breaks a 3x3 area facing you.";
    }

    private static List<String> withoutOwnLines(List<String> lore, ShardedItem sharded) {
        List<String> kept = new ArrayList<>();
        if (lore == null) {
            return kept;
        }
        String description = description(sharded);
        for (String line : lore) {
            String plain = Text.strip(line);
            if (!plain.equals(description) && !plain.startsWith(USES_PREFIX)) {
                kept.add(line);
            }
        }
        return kept;
    }
}
