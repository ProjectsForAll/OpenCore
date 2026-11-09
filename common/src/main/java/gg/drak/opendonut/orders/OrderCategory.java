package gg.drak.opendonut.orders;

import gg.drak.opendonut.util.Compat;
import java.util.Locale;
import java.util.Set;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.Material;

/**
 * The order menu's filter groups. {@link #ALL} matches everything; every item falls into
 * exactly one of the others, checked in declaration order.
 */
@RequiredArgsConstructor
public enum OrderCategory {
    ALL("all"),
    POTIONS("potions"),
    BOOKS("books"),
    FOOD("food"),
    COMBAT("combat"),
    TOOLS("tools"),
    UTILITIES("utilities"),
    BLOCKS("blocks"),
    INGREDIENTS("ingredients");

    private static final Set<Material> UTILITY_ITEMS = java.util.stream.Stream.of(Material.BUCKET, Material.WATER_BUCKET, Material.LAVA_BUCKET,
            Material.MILK_BUCKET, Material.POWDER_SNOW_BUCKET, Material.COMPASS, Material.RECOVERY_COMPASS, Material.CLOCK,
            Material.MAP, Material.FILLED_MAP, Material.SPYGLASS, Material.LEAD, Material.NAME_TAG, Material.SADDLE,
            Material.ELYTRA, Material.ENDER_PEARL, Material.ENDER_EYE, Material.FIREWORK_ROCKET, Material.TOTEM_OF_UNDYING,
            Material.EXPERIENCE_BOTTLE, Material.BUNDLE, Compat.material("WIND_CHARGE"))
            .filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.toUnmodifiableSet());

    /** The key used for this category in {@code guis/orders.yml}. */
    @Getter
    private final String key;

    public boolean contains(OrderCategory category) {
        return this == ALL || this == category;
    }

    public OrderCategory next() {
        OrderCategory[] all = values();
        return all[(ordinal() + 1) % all.length];
    }

    public static OrderCategory of(Material material) {
        String name = material.name();
        if (name.endsWith("POTION") || name.equals("TIPPED_ARROW")) {
            return POTIONS;
        }
        if (name.endsWith("BOOK")) {
            return BOOKS;
        }
        if (material.isEdible()) {
            return FOOD;
        }
        if (name.endsWith("_SWORD") || name.endsWith("_HELMET") || name.endsWith("_CHESTPLATE")
                || name.endsWith("_LEGGINGS") || name.endsWith("_BOOTS") || name.endsWith("ARROW")
                || Set.of("BOW", "CROSSBOW", "TRIDENT", "MACE", "SHIELD", "END_CRYSTAL").contains(name)) {
            return COMBAT;
        }
        if (name.endsWith("_PICKAXE") || name.endsWith("_AXE") || name.endsWith("_SHOVEL") || name.endsWith("_HOE")
                || Set.of("SHEARS", "FISHING_ROD", "FLINT_AND_STEEL", "BRUSH", "CARROT_ON_A_STICK",
                "WARPED_FUNGUS_ON_A_STICK").contains(name)) {
            return TOOLS;
        }
        if (UTILITY_ITEMS.contains(material) || name.endsWith("_BOAT") || name.endsWith("_RAFT")
                || name.endsWith("MINECART")) {
            return UTILITIES;
        }
        if (material.isBlock()) {
            return BLOCKS;
        }
        return INGREDIENTS;
    }

    public static OrderCategory byKey(String key) {
        for (OrderCategory category : values()) {
            if (category.key.equalsIgnoreCase(key == null ? "" : key.trim().toLowerCase(Locale.ROOT))) {
                return category;
            }
        }
        return null;
    }
}
