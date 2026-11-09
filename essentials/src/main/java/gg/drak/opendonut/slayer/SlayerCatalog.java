package gg.drak.opendonut.slayer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import lombok.Getter;
import lombok.experimental.UtilityClass;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;

/**
 * Every mob a player can slay, grouped into {@link SlayerCategory categories}. A track's id is
 * the entity's vanilla id ({@code zombie}, {@code ender_dragon}).
 */
@UtilityClass
public class SlayerCatalog {
    /** Levels complete at these kill counts for every mob but the bosses. */
    public static final long[] DEFAULT_TIERS = {10L, 50L, 100L, 250L, 500L, 1_000L, 2_500L, 5_000L, 10_000L, 25_000L};
    /** Bosses take far longer to find and kill, so their levels come much sooner. */
    public static final long[] BOSS_TIERS = {1L, 3L, 5L, 10L, 25L, 50L, 100L, 250L, 500L, 1_000L};

    /**
     * Living entity types that are not mobs a player slays: players themselves and
     * decorative bodies.
     */
    public static final Set<EntityType> EXCLUDED = Collections.unmodifiableSet(types("player", "armor_stand", "mannequin"));

    @Getter
    private static final Map<String, SlayerDefinition> definitions = new LinkedHashMap<>();
    @Getter
    private static final Map<EntityType, SlayerDefinition> byType = new EnumMap<>(EntityType.class);
    private static final Map<SlayerCategory, List<SlayerDefinition>> byCategory = new EnumMap<>(SlayerCategory.class);

    static {
        for (SlayerCategory category : SlayerCategory.values()) {
            byCategory.put(category, new ArrayList<>());
        }
        // Spider sits with the monsters even though it is neutral by day.
        define(SlayerCategory.MONSTERS, "zombie", "husk", "zombie_villager", "skeleton", "stray", "bogged", "parched",
                "creeper", "spider", "cave_spider", "enderman", "endermite", "silverfish", "slime", "sulfur_cube", "witch",
                "phantom", "shulker", "breeze", "creaking", "pillager", "vindicator", "evoker", "vex", "ravager",
                "illusioner");
        define(SlayerCategory.NETHER, "blaze", "ghast", "magma_cube", "piglin", "piglin_brute", "zombified_piglin",
                "hoglin", "zoglin", "strider", "wither_skeleton");
        define(SlayerCategory.AQUATIC, "cod", "salmon", "pufferfish", "tropical_fish", "squid", "glow_squid", "dolphin",
                "turtle", "axolotl", "tadpole", "guardian", "drowned", "nautilus", "zombie_nautilus");
        // Iron and snow golems are built by players and never attack them unprovoked.
        define(SlayerCategory.PASSIVE, "chicken", "cow", "mooshroom", "pig", "sheep", "rabbit", "bat", "bee", "fox",
                "ocelot", "panda", "polar_bear", "goat", "frog", "sniffer", "armadillo", "allay", "villager",
                "wandering_trader", "iron_golem", "snow_golem", "copper_golem");
        // Mobs a player can tame or ride.
        define(SlayerCategory.PETS, "wolf", "cat", "parrot", "horse", "donkey", "mule", "llama", "trader_llama", "camel",
                "camel_husk", "skeleton_horse", "zombie_horse", "happy_ghast");
        define(SlayerCategory.BOSSES, "ender_dragon", "wither", "warden", "elder_guardian", "giant");
    }

    /**
     * The entity types with these vanilla ids that this server has. Mobs from newer
     * Minecraft versions are skipped on older servers.
     */
    private static Set<EntityType> types(String... ids) {
        Map<String, EntityType> known = new java.util.HashMap<>();
        for (EntityType type : EntityType.values()) {
            if (type != EntityType.UNKNOWN) {
                known.put(id(type), type);
            }
        }
        Set<EntityType> types = new java.util.LinkedHashSet<>();
        for (String id : ids) {
            EntityType type = known.get(id);
            if (type != null) {
                types.add(type);
            }
        }
        return types;
    }

    /** The vanilla id, which stays the same where Bukkit's constant names differ between versions. */
    static String id(EntityType type) {
        return type.getKey().getKey();
    }

    private static void define(SlayerCategory category, String... ids) {
        long[] tiers = category == SlayerCategory.BOSSES ? BOSS_TIERS : DEFAULT_TIERS;
        for (EntityType type : types(ids)) {
            String id = id(type);
            SlayerDefinition definition = new SlayerDefinition(id, category, type, icon(type), displayName(type), tiers);
            definitions.put(id, definition);
            byType.put(type, definition);
            byCategory.get(category).add(definition);
        }
    }

    /** The mob's spawn egg, or a stand-in for the few mobs without one. */
    static Material icon(EntityType type) {
        Material egg = Material.matchMaterial(id(type) + "_spawn_egg");
        if (egg != null) {
            return egg;
        }
        return switch (type) {
            case ENDER_DRAGON -> Material.DRAGON_HEAD;
            case WITHER -> Material.WITHER_SKELETON_SKULL;
            case GIANT -> Material.ZOMBIE_HEAD;
            case ILLUSIONER -> Material.BOW;
            default -> Material.SKELETON_SKULL;
        };
    }

    /** {@code ZOMBIFIED_PIGLIN} as "Zombified Piglin". */
    static String displayName(EntityType type) {
        StringBuilder out = new StringBuilder();
        for (String word : id(type).split("_")) {
            if (out.length() > 0) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }

    public static SlayerDefinition get(String id) {
        return id == null ? null : definitions.get(id.toLowerCase(Locale.ROOT));
    }

    public static SlayerDefinition get(EntityType type) {
        return type == null ? null : byType.get(type);
    }

    public static List<SlayerDefinition> in(SlayerCategory category) {
        return Collections.unmodifiableList(byCategory.get(category));
    }
}
