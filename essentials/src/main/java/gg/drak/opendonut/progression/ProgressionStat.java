package gg.drak.opendonut.progression;

import gg.drak.opendonut.config.Lang;
import java.util.Locale;
import lombok.Getter;
import org.bukkit.Material;
import org.bukkit.Statistic;

/**
 * A progression category. Each one is worth {@code amount * weight} XP, with the weight
 * read from {@code progression.yml}.
 *
 * <p>A category's amount comes from one of three places: an OpenDonut counter (for what
 * vanilla does not total up: chat, joins, leaves, crafts, pickups), the block counters of
 * {@code /stats}, or untyped vanilla statistics (divided by {@code divisor}, so distances
 * read in blocks rather than centimetres).
 */
@Getter
public enum ProgressionStat {
    BROKEN_BLOCKS(1.0D, "Broken Blocks", Material.IRON_PICKAXE, "blocks_broken"),
    PLACED_BLOCKS(0.5D, "Placed Blocks", Material.GRASS_BLOCK, "blocks_placed"),
    KILLS(5.0D, "Player Kills", Material.DIAMOND_SWORD, 1, Statistic.PLAYER_KILLS),
    MOB_KILLS(2.0D, "Mob Kills", Material.ZOMBIE_HEAD, 1, Statistic.MOB_KILLS),
    FISH_CAUGHT(10.0D, "Fish Caught", Material.FISHING_ROD, 1, Statistic.FISH_CAUGHT),
    ITEMS_ENCHANTED(1.5D, "Items Enchanted", Material.ENCHANTING_TABLE, 1, Statistic.ITEM_ENCHANTED),
    CHAT_MESSAGES(0.5D, "Chat Messages", Material.OAK_SIGN),
    ITEMS_CRAFTED(10.0D, "Items Crafted", Material.CRAFTING_TABLE),
    JOINS(0.5D, "Joins", Material.OAK_DOOR),
    LEAVES(0.5D, "Leaves", Material.IRON_DOOR),
    ELYTRA_FLIGHT(1.0D, "Elytra Flight", Material.ELYTRA, 100, Statistic.AVIATE_ONE_CM),
    WALKING(1.0D, "Walking", Material.LEATHER_BOOTS, 100, Statistic.WALK_ONE_CM, Statistic.SPRINT_ONE_CM),
    SWIMMING(1.0D, "Swimming", Material.WATER_BUCKET, 100, Statistic.SWIM_ONE_CM),
    ITEMS_PICKED_UP(0.5D, "Items Picked Up", Material.HOPPER),
    ITEMS_DROPPED(0.5D, "Items Dropped", Material.DROPPER, 1, Statistic.DROP_COUNT);

    private final double defaultWeight;
    private final String displayName;
    private final Material icon;
    /** The {@code /stats} counter this category reads, or null. */
    private final String statsCounter;
    private final int divisor;
    /** Untyped vanilla statistics summed for this category; empty for counted categories. */
    private final Statistic[] vanilla;

    ProgressionStat(double defaultWeight, String displayName, Material icon) {
        this(defaultWeight, displayName, icon, null, 1);
    }

    ProgressionStat(double defaultWeight, String displayName, Material icon, String statsCounter) {
        this(defaultWeight, displayName, icon, statsCounter, 1);
    }

    ProgressionStat(double defaultWeight, String displayName, Material icon, int divisor, Statistic... vanilla) {
        this.defaultWeight = defaultWeight;
        this.displayName = displayName;
        this.icon = icon;
        this.statsCounter = null;
        this.divisor = divisor;
        this.vanilla = vanilla;
    }

    ProgressionStat(double defaultWeight, String displayName, Material icon, String statsCounter, int divisor) {
        this.defaultWeight = defaultWeight;
        this.displayName = displayName;
        this.icon = icon;
        this.statsCounter = statsCounter;
        this.divisor = divisor;
        this.vanilla = new Statistic[0];
    }

    /** The name in {@code messages.yml} under {@code menus.progression.categories}, else the built-in one. */
    public String getDisplayName() {
        String configured = Lang.text("menus.progression.categories." + key());
        return configured.isEmpty() ? displayName : configured;
    }

    /** The key used in {@code progression.yml}, placeholders, commands and as the database column. */
    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Whether OpenDonut counts this category itself, rather than reading it from elsewhere. */
    public boolean counted() {
        return statsCounter == null && vanilla.length == 0;
    }

    public static ProgressionStat byKey(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String key = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        for (ProgressionStat stat : values()) {
            if (stat.key().equals(key) || stat.displayName.equalsIgnoreCase(raw.trim())) {
                return stat;
            }
        }
        return null;
    }
}
