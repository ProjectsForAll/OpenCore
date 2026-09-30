package gg.drak.opendonut.sharded;

import gg.drak.opendonut.OpenDonut;
import java.util.Locale;
import lombok.Getter;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

/**
 * The custom enchants a sharded book or {@code /customenchant} puts on a tool. Each level
 * grants {@value ToolEnchants#USES_PER_LEVEL} uses, and the enchant wears off when they run
 * out: veinmining spends one per extra block broken, replanting one per crop replanted.
 */
public enum CustomEnchant {
    // Veinmining's data keys are the "veinminer_*" ones that tools already in the world carry.
    VEINMINING("Veinmining", ShardedItem.VEINMINING_BOOK, 10, "veinminer", null),
    // Tools already in the world may carry the one-level "replanting" flag, read as level I.
    REPLANTING("Replanting", ShardedItem.REPLANTING_BOOK, 10, "replanting", "replanting");

    @Getter
    private final String label;
    @Getter
    private final ShardedItem book;
    @Getter
    private final int maxLevel;
    @Getter
    private final NamespacedKey usesKey;
    @Getter
    private final NamespacedKey levelKey;
    /** A byte flag that older tools use to mark the enchant at level I, or null. */
    @Getter
    private final NamespacedKey legacyFlag;

    CustomEnchant(String label, ShardedItem book, int maxLevel, String keyPrefix, String legacyFlag) {
        this.label = label;
        this.book = book;
        this.maxLevel = maxLevel;
        this.usesKey = new NamespacedKey(OpenDonut.getInstance(), keyPrefix + "_uses");
        this.levelKey = new NamespacedKey(OpenDonut.getInstance(), keyPrefix + "_level");
        this.legacyFlag = legacyFlag == null ? null : new NamespacedKey(OpenDonut.getInstance(), legacyFlag);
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
