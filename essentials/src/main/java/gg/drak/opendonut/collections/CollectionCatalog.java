package gg.drak.opendonut.collections;

import gg.drak.opendonut.util.Compat;
import gg.drak.opendonut.stats.VanillaStats;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.experimental.UtilityClass;
import org.bukkit.Material;

/**
 * The built-in collections and what feeds each one: blocks broken, items dropped by mobs
 * a player kills, fish caught, buckets filled, and for the miscellaneous ones a vanilla
 * statistic (playtime, jumps, distances).
 */
@UtilityClass
public class CollectionCatalog {
    /** Levels complete at these amounts for every built-in collection. */
    public static final long[] DEFAULT_TIERS = {50L, 100L, 250L, 500L, 1_000L, 2_500L, 5_000L, 10_000L, 25_000L, 50_000L};

    @Getter
    private static final Map<String, CollectionDefinition> definitions = new LinkedHashMap<>();
    private static final Map<CollectionCategory, List<CollectionDefinition>> byCategory = new EnumMap<>(CollectionCategory.class);
    @Getter
    private static final Map<Material, String> blocks = new HashMap<>();
    @Getter
    private static final Map<Material, String> drops = new HashMap<>();
    @Getter
    private static final Map<Material, String> fish = new HashMap<>();
    @Getter
    private static final Map<Material, String> buckets = new HashMap<>();
    /** Collections counted from a vanilla statistic rather than from events, by id. */
    @Getter
    private static final Map<String, StatFeed> stats = new LinkedHashMap<>();

    static {
        for (CollectionCategory category : CollectionCategory.values()) {
            byCategory.put(category, new ArrayList<>());
        }
        CollectionCategory c = CollectionCategory.FARMING;
        define("wheat", c, Material.WHEAT, "Wheat", blocks, Material.WHEAT);
        define("carrot", c, Material.CARROT, "Carrot", blocks, Material.CARROTS);
        define("potato", c, Material.POTATO, "Potato", blocks, Material.POTATOES);
        define("pumpkin", c, Material.PUMPKIN, "Pumpkin", blocks, Material.PUMPKIN);
        define("melon", c, Material.MELON_SLICE, "Melon", blocks, Material.MELON);
        define("sugar_cane", c, Material.SUGAR_CANE, "Sugar Cane", blocks, Material.SUGAR_CANE);
        define("cactus", c, Material.CACTUS, "Cactus", blocks, Material.CACTUS);
        define("cocoa", c, Material.COCOA_BEANS, "Cocoa Beans", blocks, Material.COCOA);
        define("nether_wart", c, Material.NETHER_WART, "Nether Wart", blocks, Material.NETHER_WART);
        define("bamboo", c, Material.BAMBOO, "Bamboo", blocks, Material.BAMBOO, Material.BAMBOO_SAPLING);
        define("chicken", c, Material.CHICKEN, "Raw Chicken", drops, Material.CHICKEN);
        define("pork", c, Material.PORKCHOP, "Raw Porkchop", drops, Material.PORKCHOP);
        define("beef", c, Material.BEEF, "Raw Beef", drops, Material.BEEF);
        define("mutton", c, Material.MUTTON, "Raw Mutton", drops, Material.MUTTON);
        define("rabbit", c, Material.RABBIT, "Raw Rabbit", drops, Material.RABBIT);
        define("leather", c, Material.LEATHER, "Leather", drops, Material.LEATHER);
        define("feather", c, Material.FEATHER, "Feather", drops, Material.FEATHER);

        c = CollectionCategory.MINING;
        define("cobble", c, Material.COBBLESTONE, "Cobblestone", blocks, Material.STONE, Material.COBBLESTONE,
                Material.DEEPSLATE, Material.COBBLED_DEEPSLATE, Material.ANDESITE, Material.DIORITE, Material.GRANITE, Material.TUFF);
        define("coal", c, Material.COAL, "Coal", blocks, Material.COAL_ORE, Material.DEEPSLATE_COAL_ORE);
        define("iron", c, Material.IRON_INGOT, "Iron", blocks, Material.IRON_ORE, Material.DEEPSLATE_IRON_ORE);
        define("gold", c, Material.GOLD_INGOT, "Gold", blocks, Material.GOLD_ORE, Material.DEEPSLATE_GOLD_ORE, Material.NETHER_GOLD_ORE);
        define("copper", c, Material.COPPER_INGOT, "Copper", blocks, Material.COPPER_ORE, Material.DEEPSLATE_COPPER_ORE);
        define("diamond", c, Material.DIAMOND, "Diamond", blocks, Material.DIAMOND_ORE, Material.DEEPSLATE_DIAMOND_ORE);
        define("emerald", c, Material.EMERALD, "Emerald", blocks, Material.EMERALD_ORE, Material.DEEPSLATE_EMERALD_ORE);
        define("redstone", c, Material.REDSTONE, "Redstone", blocks, Material.REDSTONE_ORE, Material.DEEPSLATE_REDSTONE_ORE);
        define("lapis", c, Material.LAPIS_LAZULI, "Lapis Lazuli", blocks, Material.LAPIS_ORE, Material.DEEPSLATE_LAPIS_ORE);
        define("quartz", c, Material.QUARTZ, "Nether Quartz", blocks, Material.NETHER_QUARTZ_ORE);
        define("amethyst", c, Material.AMETHYST_SHARD, "Amethyst", blocks, Material.AMETHYST_BLOCK, Material.AMETHYST_CLUSTER,
                Material.LARGE_AMETHYST_BUD, Material.MEDIUM_AMETHYST_BUD, Material.SMALL_AMETHYST_BUD);
        define("obsidian", c, Material.OBSIDIAN, "Obsidian", blocks, Material.OBSIDIAN, Material.CRYING_OBSIDIAN);
        define("netherrack", c, Material.NETHERRACK, "Netherrack", blocks, Material.NETHERRACK);
        define("soul_sand", c, Material.SOUL_SAND, "Soul Sand", blocks, Material.SOUL_SAND, Material.SOUL_SOIL);
        define("basalt", c, Material.BASALT, "Basalt", blocks, Material.BASALT, Material.SMOOTH_BASALT);
        define("blackstone", c, Material.BLACKSTONE, "Blackstone", blocks, Material.BLACKSTONE, Material.GILDED_BLACKSTONE);
        define("magma_block", c, Material.MAGMA_BLOCK, "Magma Block", blocks, Material.MAGMA_BLOCK);
        define("end_stone", c, Material.END_STONE, "End Stone", blocks, Material.END_STONE);
        define("glowstone", c, Material.GLOWSTONE_DUST, "Glowstone", blocks, Material.GLOWSTONE);
        define("gravel", c, Material.GRAVEL, "Gravel", blocks, Material.GRAVEL);
        define("sand", c, Material.SAND, "Sand", blocks, Material.SAND, Material.RED_SAND);
        define("dirt", c, Material.DIRT, "Dirt", blocks, Material.DIRT, Material.GRASS_BLOCK, Material.DIRT_PATH,
                Material.COARSE_DIRT, Material.ROOTED_DIRT, Material.PODZOL, Material.MYCELIUM);
        define("clay", c, Material.CLAY_BALL, "Clay", blocks, Material.CLAY);
        define("lava_bucket", c, Material.LAVA_BUCKET, "Lava Bucket", buckets, Material.LAVA_BUCKET);
        define("water_bucket", c, Material.WATER_BUCKET, "Water Bucket", buckets, Material.WATER_BUCKET);

        c = CollectionCategory.COMBAT;
        define("rotten_flesh", c, Material.ROTTEN_FLESH, "Rotten Flesh", drops, Material.ROTTEN_FLESH);
        define("bone", c, Material.BONE, "Bone", drops, Material.BONE);
        define("string", c, Material.STRING, "String", drops, Material.STRING);
        define("spider_eye", c, Material.SPIDER_EYE, "Spider Eye", drops, Material.SPIDER_EYE);
        define("gunpowder", c, Material.GUNPOWDER, "Gunpowder", drops, Material.GUNPOWDER);
        define("ender_pearl", c, Material.ENDER_PEARL, "Ender Pearl", drops, Material.ENDER_PEARL);
        define("blaze_rod", c, Material.BLAZE_ROD, "Blaze Rod", drops, Material.BLAZE_ROD);
        define("ghast_tear", c, Material.GHAST_TEAR, "Ghast Tear", drops, Material.GHAST_TEAR);
        define("slime_ball", c, Material.SLIME_BALL, "Slimeball", drops, Material.SLIME_BALL);
        define("magma_cream", c, Material.MAGMA_CREAM, "Magma Cream", drops, Material.MAGMA_CREAM);
        define("wither_skeleton_skull", c, Material.WITHER_SKELETON_SKULL, "Wither Skeleton Skull", drops,
                Material.WITHER_SKELETON_SKULL);

        c = CollectionCategory.FORAGING;
        logs("oak_log", Material.OAK_LOG, "Oak Log", Material.OAK_WOOD, Material.STRIPPED_OAK_LOG, Material.STRIPPED_OAK_WOOD);
        logs("birch_log", Material.BIRCH_LOG, "Birch Log", Material.BIRCH_WOOD, Material.STRIPPED_BIRCH_LOG, Material.STRIPPED_BIRCH_WOOD);
        logs("spruce_log", Material.SPRUCE_LOG, "Spruce Log", Material.SPRUCE_WOOD, Material.STRIPPED_SPRUCE_LOG, Material.STRIPPED_SPRUCE_WOOD);
        logs("jungle_log", Material.JUNGLE_LOG, "Jungle Log", Material.JUNGLE_WOOD, Material.STRIPPED_JUNGLE_LOG, Material.STRIPPED_JUNGLE_WOOD);
        logs("acacia_log", Material.ACACIA_LOG, "Acacia Log", Material.ACACIA_WOOD, Material.STRIPPED_ACACIA_LOG, Material.STRIPPED_ACACIA_WOOD);
        logs("dark_oak_log", Material.DARK_OAK_LOG, "Dark Oak Log", Material.DARK_OAK_WOOD, Material.STRIPPED_DARK_OAK_LOG,
                Material.STRIPPED_DARK_OAK_WOOD);
        logs("mangrove_log", Material.MANGROVE_LOG, "Mangrove Log", Material.MANGROVE_WOOD, Material.STRIPPED_MANGROVE_LOG,
                Material.STRIPPED_MANGROVE_WOOD);
        logs("cherry_log", Material.CHERRY_LOG, "Cherry Log", Material.CHERRY_WOOD, Material.STRIPPED_CHERRY_LOG,
                Material.STRIPPED_CHERRY_WOOD);
        logs("crimson_stem", Material.CRIMSON_STEM, "Crimson Stem", Material.CRIMSON_HYPHAE, Material.STRIPPED_CRIMSON_STEM,
                Material.STRIPPED_CRIMSON_HYPHAE);
        logs("warped_stem", Material.WARPED_STEM, "Warped Stem", Material.WARPED_HYPHAE, Material.STRIPPED_WARPED_STEM,
                Material.STRIPPED_WARPED_HYPHAE);
        define("leaves", c, Material.OAK_LEAVES, "Leaves", blocks, Material.OAK_LEAVES, Material.BIRCH_LEAVES,
                Material.SPRUCE_LEAVES, Material.JUNGLE_LEAVES, Material.ACACIA_LEAVES, Material.DARK_OAK_LEAVES,
                Material.MANGROVE_LEAVES, Material.CHERRY_LEAVES, Material.AZALEA_LEAVES, Material.FLOWERING_AZALEA_LEAVES,
                Compat.material("PALE_OAK_LEAVES"));

        c = CollectionCategory.FISHING;
        define("cod", c, Material.COD, "Raw Cod", fish, Material.COD);
        define("salmon", c, Material.SALMON, "Raw Salmon", fish, Material.SALMON);
        define("tropical_fish", c, Material.TROPICAL_FISH, "Tropical Fish", fish, Material.TROPICAL_FISH);
        define("pufferfish", c, Material.PUFFERFISH, "Pufferfish", fish, Material.PUFFERFISH);
        define("lily_pad", c, Material.LILY_PAD, "Lily Pad", fish, Material.LILY_PAD);
        define("ink_sac", c, Material.INK_SAC, "Ink Sac", fish, Material.INK_SAC);
        define("prismarine_shard", c, Material.PRISMARINE_SHARD, "Prismarine Shard", fish, Material.PRISMARINE_SHARD);
        define("sponge", c, Material.SPONGE, "Sponge", fish, Material.SPONGE);

        // Amounts are hours for playtime and blocks for distances.
        long[] distance = {1_000L, 5_000L, 10_000L, 25_000L, 50_000L, 100_000L, 250_000L, 500_000L, 1_000_000L, 2_500_000L};
        long[] shortDistance = {250L, 500L, 1_000L, 2_500L, 5_000L, 10_000L, 25_000L, 50_000L, 100_000L, 250_000L};
        stat("playtime", Material.CLOCK, "Playtime (Hours)", VanillaStats.Custom.PLAY_TIME, 72_000L,
                1L, 5L, 10L, 25L, 50L, 100L, 250L, 500L, 1_000L, 2_500L);
        stat("jumps", Material.RABBIT_FOOT, "Jumps", VanillaStats.Custom.JUMP, 1L,
                500L, 1_000L, 2_500L, 5_000L, 10_000L, 25_000L, 50_000L, 100_000L, 250_000L, 500_000L);
        stat("walk_distance", Material.LEATHER_BOOTS, "Walk Distance", VanillaStats.Custom.WALK_ONE_CM, 100L, distance);
        stat("sprint_distance", Material.SUGAR, "Sprint Distance", VanillaStats.Custom.SPRINT_ONE_CM, 100L, distance);
        stat("swim_distance", Material.TURTLE_HELMET, "Swim Distance", VanillaStats.Custom.SWIM_ONE_CM, 100L, shortDistance);
        stat("elytra_distance", Material.ELYTRA, "Elytra Distance", VanillaStats.Custom.AVIATE_ONE_CM, 100L, distance);
        stat("fly_distance", Material.FEATHER, "Fly Distance", VanillaStats.Custom.FLY_ONE_CM, 100L, shortDistance);
        stat("sneak_distance", Material.CHAINMAIL_BOOTS, "Sneak Distance", VanillaStats.Custom.CROUCH_ONE_CM, 100L,
                100L, 250L, 500L, 1_000L, 2_500L, 5_000L, 10_000L, 25_000L, 50_000L, 100_000L);
    }

    /**
     * A collection fed by a vanilla statistic: the statistic divided by {@code divisor}
     * (ticks to hours, centimetres to blocks), rounded down.
     */
    public record StatFeed(VanillaStats.Custom statistic, long divisor) {
        public long amount(VanillaStats source) {
            return source.get(statistic) / divisor;
        }
    }

    private static void stat(String id, Material icon, String name, VanillaStats.Custom statistic, long divisor, long... tiers) {
        CollectionDefinition definition = new CollectionDefinition(id, CollectionCategory.MISCELLANEOUS, icon, name, tiers);
        definitions.put(id, definition);
        byCategory.get(CollectionCategory.MISCELLANEOUS).add(definition);
        stats.put(id, new StatFeed(statistic, divisor));
    }

    private static void logs(String id, Material log, String name, Material... variants) {
        define(id, CollectionCategory.FORAGING, log, name, blocks, log);
        for (Material variant : variants) {
            if (variant != null) {
                blocks.put(variant, id);
            }
        }
    }

    private static void define(String id, CollectionCategory category, Material icon, String name,
                               Map<Material, String> source, Material... materials) {
        CollectionDefinition definition = new CollectionDefinition(id, category, icon, name, DEFAULT_TIERS);
        definitions.put(id, definition);
        byCategory.get(category).add(definition);
        // Null stands for a material from a newer Minecraft version than this server's.
        for (Material material : materials) {
            if (material != null) {
                source.put(material, id);
            }
        }
    }

    public static CollectionDefinition get(String id) {
        return id == null ? null : definitions.get(id);
    }

    public static List<CollectionDefinition> in(CollectionCategory category) {
        return Collections.unmodifiableList(byCategory.get(category));
    }

    /** Crops count only once fully grown, so breaking a fresh seedling earns nothing. */
    public static boolean needsMaturity(Material block) {
        return switch (block) {
            case WHEAT, CARROTS, POTATOES, BEETROOTS, NETHER_WART, COCOA -> true;
            default -> false;
        };
    }
}
