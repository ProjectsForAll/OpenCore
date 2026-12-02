package gg.drak.opencore.collections;

import gg.drak.opencore.config.Lang;
import java.util.Locale;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.Material;

/** The collection groups shown in {@code /collections}, in menu order. */
@Getter
@RequiredArgsConstructor
public enum CollectionCategory {
    FARMING("Farming", Material.WHEAT, "&#FFCC00"),
    MINING("Mining", Material.COBBLESTONE, "&#C0C0C0"),
    COMBAT("Combat", Material.BONE, "&#FF5555"),
    FORAGING("Foraging", Material.OAK_LOG, "&#55FF55"),
    FISHING("Fishing", Material.COD, "&#55FFFF"),
    MISCELLANEOUS("Miscellaneous", Material.CLOCK, "&#D17BFF");

    private final String displayName;
    private final Material icon;
    private final String accent;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The name in {@code messages.yml} under {@code menus.collections.categories.<id>.name}, else the built-in one. */
    public String getDisplayName() {
        String configured = Lang.text("menus.collections.categories." + id() + ".name");
        return configured.isEmpty() ? displayName : configured;
    }

    /** The colour in {@code messages.yml} under {@code menus.collections.categories.<id>.accent}, else the built-in one. */
    public String getAccent() {
        String configured = Lang.text("menus.collections.categories." + id() + ".accent");
        return configured.isEmpty() ? accent : configured;
    }

    /**
     * Whether this category's amounts are items, so they add up into category and overall
     * totals. Miscellaneous collections count hours and blocks travelled, which do not.
     */
    public boolean summable() {
        return this != MISCELLANEOUS;
    }

    /** Matches the enum name or the display name, any case; null when neither matches. */
    public static CollectionCategory byName(String raw) {
        if (raw == null) {
            return null;
        }
        for (CollectionCategory category : values()) {
            if (category.name().equalsIgnoreCase(raw) || category.displayName.equalsIgnoreCase(raw)
                    || category.getDisplayName().equalsIgnoreCase(raw)) {
                return category;
            }
        }
        return null;
    }
}
