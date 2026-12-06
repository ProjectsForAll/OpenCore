package gg.drak.opencore.sharded;

import gg.drak.opencore.util.Keys;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.util.Text;
import java.util.ArrayList;
import java.util.List;
import lombok.experimental.UtilityClass;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/**
 * Uses of the sharded tools that wear out ({@link ShardedItem#hasUses()}): the bore pickaxe
 * and shovel ({@code bore.uses} in config.yml) and the woodchopper axe
 * ({@code woodchopper.uses}). Each bore break or felled tree spends one use, and at 0 the
 * tool becomes the plain netherite tool. A tool without stored uses counts as having all of
 * them.
 *
 * <p>Each tool also stores the maximum its uses were counted against. When the configured
 * maximum differs, the uses already spent carry over: a bore at 980/1000 reads as 236/256.
 *
 * <p>The tool's own lore lines sit below any {@link CustomEnchant} lines, and each side
 * rewrites only its own lines.
 */
@UtilityClass
public class LimitedTools {
    // The data keys are the "bore_*" ones that bores already in the world carry.
    private static final NamespacedKey USES = Keys.of("bore_uses");
    private static final NamespacedKey MAX = Keys.of("bore_max_uses");
    /** The maximum that bores storing uses without {@link #MAX} were made with. */
    private static final int LEGACY_MAX = 1000;
    private static final String USES_PREFIX = "Uses left: ";
    /** Description lines that bores already in the world may carry. */
    private static final List<String> LEGACY_DESCRIPTIONS = List.of("Breaks a 3x3 area facing you.", "Digs a 3x3 area facing you.");

    public static int maxUses(ShardedItem sharded) {
        String path = sharded == ShardedItem.WOODCHOPPER_AXE ? "woodchopper.uses" : "bore.uses";
        return Math.max(1, OpenCore.getInstance().getConf().integer(path, 256));
    }

    public static int uses(ItemStack item) {
        ShardedItem sharded = ShardedItem.of(item);
        if (sharded == null || !sharded.hasUses()) {
            return 0;
        }
        int max = maxUses(sharded);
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
        if (sharded == null || !sharded.hasUses()) {
            return;
        }
        int max = maxUses(sharded);
        int value = Math.max(0, Math.min(max, uses));
        Compat.editMeta(item, meta -> {
            meta.getPersistentDataContainer().set(USES, PersistentDataType.INTEGER, value);
            meta.getPersistentDataContainer().set(MAX, PersistentDataType.INTEGER, max);
            List<String> lore = withoutOwnLines(meta.getLore());
            lore.add(Text.itemLegacy("&#FFFFFF" + description(sharded)));
            lore.add(Text.itemLegacy("&#AAAAAA" + USES_PREFIX + "&#FFFFFF" + value + "&#AAAAAA/" + max));
            meta.setLore(lore);
        });
    }

    /** Takes the use data and lore lines off {@code item}, keeping any enchant lines. */
    static void clear(ItemStack item) {
        Compat.editMeta(item, meta -> {
            meta.getPersistentDataContainer().remove(USES);
            meta.getPersistentDataContainer().remove(MAX);
            List<String> lore = withoutOwnLines(meta.getLore());
            meta.setLore(lore.isEmpty() ? null : lore);
        });
    }

    private static String description(ShardedItem sharded) {
        return switch (sharded) {
            case BORE_SHOVEL -> "Digs a 3x3x3 area around the block.";
            case WOODCHOPPER_AXE -> "Fells the whole tree at once.";
            default -> "Breaks a 3x3x3 area around the block.";
        };
    }

    private static boolean isOwnLine(String plain) {
        if (plain.startsWith(USES_PREFIX) || LEGACY_DESCRIPTIONS.contains(plain)) {
            return true;
        }
        for (ShardedItem sharded : ShardedItem.values()) {
            if (sharded.hasUses() && plain.equals(description(sharded))) {
                return true;
            }
        }
        return false;
    }

    private static List<String> withoutOwnLines(List<String> lore) {
        List<String> kept = new ArrayList<>();
        if (lore == null) {
            return kept;
        }
        for (String line : lore) {
            if (!isOwnLine(Text.strip(line))) {
                kept.add(line);
            }
        }
        return kept;
    }
}
