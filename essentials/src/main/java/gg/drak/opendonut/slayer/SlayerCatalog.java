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
    public static final Set<EntityType> EXCLUDED = Set.of(EntityType.PLAYER, EntityType.ARMOR_STAND, EntityType.MANNEQUIN);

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
        define(SlayerCategory.MONSTERS, EntityType.ZOMBIE, EntityType.HUSK, EntityType.ZOMBIE_VILLAGER, EntityType.SKELETON,
                EntityType.STRAY, EntityType.BOGGED, EntityType.PARCHED, EntityType.CREEPER, EntityType.SPIDER,
                EntityType.CAVE_SPIDER, EntityType.ENDERMAN, EntityType.ENDERMITE, EntityType.SILVERFISH, EntityType.SLIME,
                EntityType.SULFUR_CUBE, EntityType.WITCH, EntityType.PHANTOM, EntityType.SHULKER, EntityType.BREEZE,
                EntityType.CREAKING, EntityType.PILLAGER, EntityType.VINDICATOR, EntityType.EVOKER, EntityType.VEX,
                EntityType.RAVAGER, EntityType.ILLUSIONER);
        define(SlayerCategory.NETHER, EntityType.BLAZE, EntityType.GHAST, EntityType.MAGMA_CUBE, EntityType.PIGLIN,
                EntityType.PIGLIN_BRUTE, EntityType.ZOMBIFIED_PIGLIN, EntityType.HOGLIN, EntityType.ZOGLIN,
                EntityType.STRIDER, EntityType.WITHER_SKELETON);
        define(SlayerCategory.AQUATIC, EntityType.COD, EntityType.SALMON, EntityType.PUFFERFISH, EntityType.TROPICAL_FISH,
                EntityType.SQUID, EntityType.GLOW_SQUID, EntityType.DOLPHIN, EntityType.TURTLE, EntityType.AXOLOTL,
                EntityType.TADPOLE, EntityType.GUARDIAN, EntityType.DROWNED, EntityType.NAUTILUS, EntityType.ZOMBIE_NAUTILUS);
        // Iron and snow golems are built by players and never attack them unprovoked.
        define(SlayerCategory.PASSIVE, EntityType.CHICKEN, EntityType.COW, EntityType.MOOSHROOM, EntityType.PIG,
                EntityType.SHEEP, EntityType.RABBIT, EntityType.BAT, EntityType.BEE, EntityType.FOX, EntityType.OCELOT,
                EntityType.PANDA, EntityType.POLAR_BEAR, EntityType.GOAT, EntityType.FROG, EntityType.SNIFFER,
                EntityType.ARMADILLO, EntityType.ALLAY, EntityType.VILLAGER, EntityType.WANDERING_TRADER,
                EntityType.IRON_GOLEM, EntityType.SNOW_GOLEM, EntityType.COPPER_GOLEM);
        // Mobs a player can tame or ride.
        define(SlayerCategory.PETS, EntityType.WOLF, EntityType.CAT, EntityType.PARROT, EntityType.HORSE, EntityType.DONKEY,
                EntityType.MULE, EntityType.LLAMA, EntityType.TRADER_LLAMA, EntityType.CAMEL, EntityType.CAMEL_HUSK,
                EntityType.SKELETON_HORSE, EntityType.ZOMBIE_HORSE, EntityType.HAPPY_GHAST);
        define(SlayerCategory.BOSSES, EntityType.ENDER_DRAGON, EntityType.WITHER, EntityType.WARDEN,
                EntityType.ELDER_GUARDIAN, EntityType.GIANT);
    }

    private static void define(SlayerCategory category, EntityType... types) {
        long[] tiers = category == SlayerCategory.BOSSES ? BOSS_TIERS : DEFAULT_TIERS;
        for (EntityType type : types) {
            String id = type.name().toLowerCase(Locale.ROOT);
            SlayerDefinition definition = new SlayerDefinition(id, category, type, icon(type), displayName(type), tiers);
            definitions.put(id, definition);
            byType.put(type, definition);
            byCategory.get(category).add(definition);
        }
    }

    /** The mob's spawn egg, or a stand-in for the few mobs without one. */
    static Material icon(EntityType type) {
        Material egg = Material.matchMaterial(type.name() + "_SPAWN_EGG");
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
        for (String word : type.name().toLowerCase(Locale.ROOT).split("_")) {
            if (!out.isEmpty()) {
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
