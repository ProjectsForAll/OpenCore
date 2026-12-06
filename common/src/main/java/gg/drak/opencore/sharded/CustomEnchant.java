package gg.drak.opencore.sharded;

import gg.drak.opencore.util.Keys;
import gg.drak.opencore.OpenCore;
import java.util.Locale;
import lombok.Getter;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

/**
 * The custom enchants a sharded book or {@code /customenchant} puts on a tool. Each level
 * grants {@link #getUsesPerLevel()} uses (512 for veinmining, 1000 for replanting), and the
 * enchant wears off when they run out. One use is one break: a veinmine spends one however
 * many blocks it takes, and replanting spends one per break however many crops it replants.
 */
public enum CustomEnchant {
    // Veinmining's data keys are the "veinminer_*" ones that tools already in the world carry.
    VEINMINING("Veinmining", ShardedItem.VEINMINING_BOOK, 10, 512, "veinminer", null),
    // Tools already in the world may carry the one-level "replanting" flag, read as level I.
    REPLANTING("Replanting", ShardedItem.REPLANTING_BOOK, 10, 1000, "replanting", "replanting");

    @Getter
    private final String label;
    @Getter
    private final ShardedItem book;
    @Getter
    private final int maxLevel;
    @Getter
    private final int usesPerLevel;
    @Getter
    private final NamespacedKey usesKey;
    @Getter
    private final NamespacedKey levelKey;
    /** A byte flag that older tools use to mark the enchant at level I, or null. */
    @Getter
    private final NamespacedKey legacyFlag;

    CustomEnchant(String label, ShardedItem book, int maxLevel, int usesPerLevel, String keyPrefix, String legacyFlag) {
        this.label = label;
        this.book = book;
        this.maxLevel = maxLevel;
        this.usesPerLevel = usesPerLevel;
        this.usesKey = Keys.of(keyPrefix + "_uses");
        this.levelKey = Keys.of(keyPrefix + "_level");
        this.legacyFlag = legacyFlag == null ? null : Keys.of(legacyFlag);
    }

    /** The uses the enchant has at {@code level} when freshly applied. */
    public int maxUses(int level) {
        return Math.max(1, level) * usesPerLevel;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The label with the level as a numeral, leaving out {@code I} for single-level enchants. */
    public String label(int level) {
        return maxLevel == 1 ? label : label + " " + ToolEnchants.roman(level);
    }

    public boolean canApply(ItemStack tool) {
        if (tool == null || tool.getType().isAir()) {
            return false;
        }
        return this == VEINMINING ? ToolEnchants.canTakeVeinmining(tool.getType()) : ToolEnchants.canTakeReplanting(tool.getType());
    }

    /** The level on the tool, or 0 when it does not have this enchant. */
    public int level(ItemStack tool) {
        return ToolEnchants.level(tool, this);
    }

    /** Uses left on the tool, or 0 when it does not have this enchant. */
    public int uses(ItemStack tool) {
        return ToolEnchants.uses(tool, this);
    }

    /** Puts the enchant on the tool at {@code level} with full uses, replacing any level it already had. */
    public void apply(ItemStack tool, int level) {
        ToolEnchants.set(tool, this, level);
    }

    /** Spends {@code used} uses; returns what is left, the enchant coming off at 0. */
    public int use(ItemStack tool, int used) {
        return ToolEnchants.use(tool, this, used);
    }

    public void remove(ItemStack tool) {
        ToolEnchants.remove(tool, this);
    }

    public ItemStack createBook(int level) {
        return book.create(level);
    }

    /** Accepts {@code veinminer}, the id that commands and configs already in use may give. */
    public static CustomEnchant byId(String id) {
        if (id == null) {
            return null;
        }
        String name = id.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        if (name.equals("VEINMINER")) {
            return VEINMINING;
        }
        try {
            return valueOf(name);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    /** The enchant a sharded book carries, or null for anything else. */
    public static CustomEnchant byBook(ShardedItem item) {
        for (CustomEnchant enchant : values()) {
            if (enchant.book == item) {
                return enchant;
            }
        }
        return null;
    }
}
