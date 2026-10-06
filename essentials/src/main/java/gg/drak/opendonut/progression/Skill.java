package gg.drak.opendonut.progression;

import java.util.Locale;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.Material;
import org.bukkit.Tag;

/** A cosmetic skill. Each matching action is worth one skill XP; levels are every {@code progression.skill-xp-per-level}. */
@Getter
@RequiredArgsConstructor
public enum Skill {
    MINING("Mining", Material.IRON_PICKAXE),
    FARMING("Farming", Material.IRON_HOE),
    COMBAT("Combat", Material.IRON_SWORD),
    FISHING("Fishing", Material.FISHING_ROD),
    FORAGING("Foraging", Material.IRON_AXE),
    ENCHANTING("Enchanting", Material.ENCHANTING_TABLE),
    CRAFTING("Crafting", Material.CRAFTING_TABLE),
    EXCAVATION("Excavation", Material.IRON_SHOVEL),
    ARCHERY("Archery", Material.BOW);

    private final String displayName;
    private final Material icon;

    /** The database column holding this skill's XP. */
    public String column() {
        return "skill_" + name().toLowerCase(Locale.ROOT);
    }

    /** The skill breaking {@code material} trains, or null. */
    public static Skill forBreak(Material material) {
        if (material == null || material.isAir()) {
            return null;
        }
        if (farming(material)) {
            return FARMING;
        }
        if (Tag.MINEABLE_PICKAXE.isTagged(material)) {
            return MINING;
        }
        if (Tag.MINEABLE_AXE.isTagged(material)) {
            return FORAGING;
        }
        if (Tag.MINEABLE_SHOVEL.isTagged(material)) {
            return EXCAVATION;
        }
        return null;
    }

    /** The skill placing {@code material} trains, or null. */
    public static Skill forPlace(Material material) {
        if (material == null || material.isAir()) {
            return null;
        }
        if (farming(material)) {
            return FARMING;
        }
        if (Tag.MINEABLE_SHOVEL.isTagged(material)) {
            return EXCAVATION;
        }
        return null;
    }

    private static boolean farming(Material material) {
        return switch (material) {
            case WHEAT, CARROTS, POTATOES, BEETROOTS, NETHER_WART, COCOA, SUGAR_CANE, CACTUS, PUMPKIN, MELON,
                 SWEET_BERRY_BUSH, CAVE_VINES, CAVE_VINES_PLANT -> true;
            default -> Tag.CROPS.isTagged(material) || Tag.SAPLINGS.isTagged(material);
        };
    }
}
