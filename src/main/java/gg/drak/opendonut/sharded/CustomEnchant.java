package gg.drak.opendonut.sharded;

import java.util.Locale;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.inventory.ItemStack;

/**
 * The custom enchants a sharded book or {@code /customenchant} puts on a tool. Veinminer's
 * level multiplies its uses ({@value ToolEnchants#VEINMINER_USES_PER_LEVEL} per level);
 * replanting has a single level.
 */
@RequiredArgsConstructor
public enum CustomEnchant {
    VEINMINER("Veinminer", ShardedItem.VEINMINER_BOOK, 10),
    REPLANTING("Replanting", ShardedItem.REPLANTING_BOOK, 1);

    @Getter
    private final String label;
    @Getter
    private final ShardedItem book;
    @Getter
    private final int maxLevel;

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
        return this == VEINMINER ? ToolEnchants.canTakeVeinminer(tool.getType()) : ToolEnchants.canTakeReplanting(tool.getType());
    }

    /** The level on the tool, or 0 when it does not have this enchant. */
    public int level(ItemStack tool) {
        return this == VEINMINER ? ToolEnchants.veinminerLevel(tool) : ToolEnchants.hasReplanting(tool) ? 1 : 0;
    }

    /** Puts the enchant on the tool at {@code level}, replacing any level it already had. */
    public void apply(ItemStack tool, int level) {
        if (this == VEINMINER) {
            ToolEnchants.setVeinminer(tool, level);
        } else {
            ToolEnchants.addReplanting(tool);
        }
    }

    public void remove(ItemStack tool) {
        if (this == VEINMINER) {
            ToolEnchants.removeVeinminer(tool);
        } else {
            ToolEnchants.removeReplanting(tool);
        }
    }

    public ItemStack createBook(int level) {
        return book.create(level);
    }

    public static CustomEnchant byId(String id) {
        if (id == null) {
            return null;
        }
        try {
            return valueOf(id.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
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
