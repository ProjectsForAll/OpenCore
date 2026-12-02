package gg.drak.opencore.slayer;

import gg.drak.opencore.config.Lang;
import java.util.Locale;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.Material;

/**
 * The mob groups shown in {@code /slayer}, in menu order. Every mob belongs to exactly one.
 * Menus list {@link SlayerCatalog#categories()}, which leaves out categories without tracks.
 */
@Getter
@RequiredArgsConstructor
public enum SlayerCategory {
    MONSTERS("Monsters", Material.ZOMBIE_HEAD, "&#FF5555"),
    NETHER("Nether", Material.NETHERRACK, "&#FF8C3A"),
    AQUATIC("Aquatic", Material.HEART_OF_THE_SEA, "&#55FFFF"),
    PASSIVE("Passive", Material.WHEAT, "&#55FF55"),
    PETS("Pets", Material.BONE, "&#FFCC00"),
    BOSSES("Bosses", Material.DRAGON_HEAD, "&#D17BFF"),
    /** MythicMobs tracks from {@code slayer.mythic-mobs.tracks}; hidden while it has none. */
    MYTHIC("MythicMobs", Material.SPAWNER, "&#FF55C8");

    private final String displayName;
    private final Material icon;
    private final String accent;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The name in {@code messages.yml} under {@code menus.slayer.categories.<id>.name}, else the built-in one. */
    public String getDisplayName() {
        String configured = Lang.text("menus.slayer.categories." + id() + ".name");
        return configured.isEmpty() ? displayName : configured;
    }

    /** The colour in {@code messages.yml} under {@code menus.slayer.categories.<id>.accent}, else the built-in one. */
    public String getAccent() {
        String configured = Lang.text("menus.slayer.categories." + id() + ".accent");
        return configured.isEmpty() ? accent : configured;
    }

    /** Matches the enum name or the display name, any case; null when neither matches. */
    public static SlayerCategory byName(String raw) {
        if (raw == null) {
            return null;
        }
        for (SlayerCategory category : values()) {
            if (category.name().equalsIgnoreCase(raw) || category.displayName.equalsIgnoreCase(raw)
                    || category.getDisplayName().equalsIgnoreCase(raw)) {
                return category;
            }
        }
        return null;
    }
}
