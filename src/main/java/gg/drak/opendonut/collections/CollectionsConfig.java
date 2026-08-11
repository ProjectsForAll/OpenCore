package gg.drak.opendonut.collections;

import gg.drak.opendonut.DonutSMPCore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;

public final class CollectionsConfig {
   private static final String ROOT = "collections.";
   private static final long[] DEFAULT_KARMA_PER_LEVEL = {
      10L, 25L, 50L, 100L, 175L, 275L, 400L, 600L, 900L, 1500L
   };

   private final boolean trackBlockBreak;
   private final boolean trackMobKills;
   private final boolean trackFishing;
   private final boolean tierRewardsEnabled;
   private final long[] karmaPerLevel;
   private final boolean remindOnJoin;
   private final int remindIntervalMinutes;
   private final Map<String, CollectionDefinition> definitionsById;
   private final Map<CollectionCategory, List<CollectionDefinition>> definitionsByCategory;

   private CollectionsConfig(
      boolean trackBlockBreak,
      boolean trackMobKills,
      boolean trackFishing,
      boolean tierRewardsEnabled,
      long[] karmaPerLevel,
      boolean remindOnJoin,
      int remindIntervalMinutes,
      Map<String, CollectionDefinition> definitionsById,
      Map<CollectionCategory, List<CollectionDefinition>> definitionsByCategory
   ) {
      this.trackBlockBreak = trackBlockBreak;
      this.trackMobKills = trackMobKills;
      this.trackFishing = trackFishing;
      this.tierRewardsEnabled = tierRewardsEnabled;
      this.karmaPerLevel = karmaPerLevel;
      this.remindOnJoin = remindOnJoin;
      this.remindIntervalMinutes = remindIntervalMinutes;
      this.definitionsById = definitionsById;
      this.definitionsByCategory = definitionsByCategory;
   }

   public static CollectionsConfig load() {
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      FileConfiguration config = plugin.getConfig();
      boolean trackBlockBreak = config.getBoolean(ROOT + "track-block-break", true);
      boolean trackMobKills = config.getBoolean(ROOT + "track-mob-kills", true);
      boolean trackFishing = config.getBoolean(ROOT + "track-fishing", true);
      boolean tierRewardsEnabled = config.getBoolean(ROOT + "tier-rewards.enabled", true);
      boolean remindOnJoin = config.getBoolean(ROOT + "tier-rewards.remind-on-join", true);
      int remindIntervalMinutes = Math.max(0, config.getInt(ROOT + "tier-rewards.remind-interval-minutes", 60));
      long[] karmaPerLevel = loadKarmaPerLevel(config);

      LinkedHashMap<String, CollectionDefinition> byId = new LinkedHashMap<>();
      for (CollectionDefinition definition : defaultDefinitions()) {
         byId.put(definition.id(), definition);
      }

      EnumMap<CollectionCategory, List<CollectionDefinition>> byCategory = new EnumMap<>(CollectionCategory.class);
      for (CollectionCategory category : CollectionCategory.values()) {
         byCategory.put(category, new ArrayList<>());
      }
      for (CollectionDefinition definition : byId.values()) {
         byCategory.get(definition.category()).add(definition);
      }

      return new CollectionsConfig(
         trackBlockBreak,
         trackMobKills,
         trackFishing,
         tierRewardsEnabled,
         karmaPerLevel,
         remindOnJoin,
         remindIntervalMinutes,
         Collections.unmodifiableMap(byId),
         byCategory
      );
   }

   private static long[] loadKarmaPerLevel(FileConfiguration config) {
      List<Long> configured = config.getLongList(ROOT + "tier-rewards.karma-per-level");
      long[] karma = new long[DEFAULT_KARMA_PER_LEVEL.length];
      for (int i = 0; i < karma.length; i++) {
         if (configured != null && i < configured.size()) {
            karma[i] = Math.max(0L, configured.get(i));
         } else {
            karma[i] = DEFAULT_KARMA_PER_LEVEL[i];
         }
      }
      return karma;
   }

   private static List<CollectionDefinition> defaultDefinitions() {
      long[] tiers = CollectionDefinition.DEFAULT_TIERS;
      return List.of(
         def("wheat", CollectionCategory.FARMING, Material.WHEAT, "Wheat", tiers),
         def("carrot", CollectionCategory.FARMING, Material.CARROT, "Carrot", tiers),
         def("potato", CollectionCategory.FARMING, Material.POTATO, "Potato", tiers),
         def("pumpkin", CollectionCategory.FARMING, Material.PUMPKIN, "Pumpkin", tiers),
         def("melon", CollectionCategory.FARMING, Material.MELON_SLICE, "Melon", tiers),
         def("sugar_cane", CollectionCategory.FARMING, Material.SUGAR_CANE, "Sugar Cane", tiers),
         def("cactus", CollectionCategory.FARMING, Material.CACTUS, "Cactus", tiers),
         def("cocoa", CollectionCategory.FARMING, Material.COCOA_BEANS, "Cocoa Beans", tiers),
         def("nether_wart", CollectionCategory.FARMING, Material.NETHER_WART, "Nether Wart", tiers),
         def("bamboo", CollectionCategory.FARMING, Material.BAMBOO, "Bamboo", tiers),
         def("chicken", CollectionCategory.FARMING, Material.CHICKEN, "Raw Chicken", tiers),
         def("pork", CollectionCategory.FARMING, Material.PORKCHOP, "Raw Porkchop", tiers),
         def("beef", CollectionCategory.FARMING, Material.BEEF, "Raw Beef", tiers),
         def("mutton", CollectionCategory.FARMING, Material.MUTTON, "Raw Mutton", tiers),
         def("rabbit", CollectionCategory.FARMING, Material.RABBIT, "Raw Rabbit", tiers),
         def("leather", CollectionCategory.FARMING, Material.LEATHER, "Leather", tiers),
         def("feather", CollectionCategory.FARMING, Material.FEATHER, "Feather", tiers),

         def("cobble", CollectionCategory.MINING, Material.COBBLESTONE, "Cobblestone", tiers),
         def("coal", CollectionCategory.MINING, Material.COAL, "Coal", tiers),
         def("iron", CollectionCategory.MINING, Material.IRON_INGOT, "Iron", tiers),
         def("gold", CollectionCategory.MINING, Material.GOLD_INGOT, "Gold", tiers),
         def("copper", CollectionCategory.MINING, Material.COPPER_INGOT, "Copper", tiers),
         def("diamond", CollectionCategory.MINING, Material.DIAMOND, "Diamond", tiers),
         def("emerald", CollectionCategory.MINING, Material.EMERALD, "Emerald", tiers),
         def("redstone", CollectionCategory.MINING, Material.REDSTONE, "Redstone", tiers),
         def("lapis", CollectionCategory.MINING, Material.LAPIS_LAZULI, "Lapis Lazuli", tiers),
         def("quartz", CollectionCategory.MINING, Material.QUARTZ, "Nether Quartz", tiers),
         def("amethyst", CollectionCategory.MINING, Material.AMETHYST_SHARD, "Amethyst", tiers),
         def("obsidian", CollectionCategory.MINING, Material.OBSIDIAN, "Obsidian", tiers),
         def("netherrack", CollectionCategory.MINING, Material.NETHERRACK, "Netherrack", tiers),
         def("soul_sand", CollectionCategory.MINING, Material.SOUL_SAND, "Soul Sand", tiers),
         def("basalt", CollectionCategory.MINING, Material.BASALT, "Basalt", tiers),
         def("blackstone", CollectionCategory.MINING, Material.BLACKSTONE, "Blackstone", tiers),
         def("magma_block", CollectionCategory.MINING, Material.MAGMA_BLOCK, "Magma Block", tiers),
         def("end_stone", CollectionCategory.MINING, Material.END_STONE, "End Stone", tiers),
         def("glowstone", CollectionCategory.MINING, Material.GLOWSTONE_DUST, "Glowstone", tiers),
         def("gravel", CollectionCategory.MINING, Material.GRAVEL, "Gravel", tiers),
         def("sand", CollectionCategory.MINING, Material.SAND, "Sand", tiers),
         def("dirt", CollectionCategory.MINING, Material.DIRT, "Dirt", tiers),
         def("lava_bucket", CollectionCategory.MINING, Material.LAVA_BUCKET, "Lava Bucket", tiers),

         def("rotten_flesh", CollectionCategory.COMBAT, Material.ROTTEN_FLESH, "Rotten Flesh", tiers),
         def("bone", CollectionCategory.COMBAT, Material.BONE, "Bone", tiers),
         def("string", CollectionCategory.COMBAT, Material.STRING, "String", tiers),
         def("spider_eye", CollectionCategory.COMBAT, Material.SPIDER_EYE, "Spider Eye", tiers),
         def("gunpowder", CollectionCategory.COMBAT, Material.GUNPOWDER, "Gunpowder", tiers),
         def("ender_pearl", CollectionCategory.COMBAT, Material.ENDER_PEARL, "Ender Pearl", tiers),
         def("blaze_rod", CollectionCategory.COMBAT, Material.BLAZE_ROD, "Blaze Rod", tiers),
         def("ghast_tear", CollectionCategory.COMBAT, Material.GHAST_TEAR, "Ghast Tear", tiers),
         def("slime_ball", CollectionCategory.COMBAT, Material.SLIME_BALL, "Slimeball", tiers),
         def("magma_cream", CollectionCategory.COMBAT, Material.MAGMA_CREAM, "Magma Cream", tiers),

         def("oak_log", CollectionCategory.FORAGING, Material.OAK_LOG, "Oak Log", tiers),
         def("birch_log", CollectionCategory.FORAGING, Material.BIRCH_LOG, "Birch Log", tiers),
         def("spruce_log", CollectionCategory.FORAGING, Material.SPRUCE_LOG, "Spruce Log", tiers),
         def("jungle_log", CollectionCategory.FORAGING, Material.JUNGLE_LOG, "Jungle Log", tiers),
         def("acacia_log", CollectionCategory.FORAGING, Material.ACACIA_LOG, "Acacia Log", tiers),
         def("dark_oak_log", CollectionCategory.FORAGING, Material.DARK_OAK_LOG, "Dark Oak Log", tiers),
         def("mangrove_log", CollectionCategory.FORAGING, Material.MANGROVE_LOG, "Mangrove Log", tiers),
         def("cherry_log", CollectionCategory.FORAGING, Material.CHERRY_LOG, "Cherry Log", tiers),
         def("crimson_stem", CollectionCategory.FORAGING, Material.CRIMSON_STEM, "Crimson Stem", tiers),
         def("warped_stem", CollectionCategory.FORAGING, Material.WARPED_STEM, "Warped Stem", tiers),
         def("leaves", CollectionCategory.FORAGING, Material.OAK_LEAVES, "Leaves", tiers),

         def("cod", CollectionCategory.FISHING, Material.COD, "Raw Cod", tiers),
         def("salmon", CollectionCategory.FISHING, Material.SALMON, "Raw Salmon", tiers),
         def("tropical_fish", CollectionCategory.FISHING, Material.TROPICAL_FISH, "Tropical Fish", tiers),
         def("pufferfish", CollectionCategory.FISHING, Material.PUFFERFISH, "Pufferfish", tiers),
         def("lily_pad", CollectionCategory.FISHING, Material.LILY_PAD, "Lily Pad", tiers),
         def("ink_sac", CollectionCategory.FISHING, Material.INK_SAC, "Ink Sac", tiers),
         def("clay", CollectionCategory.FISHING, Material.CLAY_BALL, "Clay", tiers),
         def("prismarine_shard", CollectionCategory.FISHING, Material.PRISMARINE_SHARD, "Prismarine Shard", tiers),
         def("sponge", CollectionCategory.FISHING, Material.SPONGE, "Sponge", tiers),
         def("water_bucket", CollectionCategory.FISHING, Material.WATER_BUCKET, "Water Bucket", tiers)
      );
   }

   private static CollectionDefinition def(
      String id,
      CollectionCategory category,
      Material icon,
      String displayName,
      long[] tiers
   ) {
      return new CollectionDefinition(id, category, icon, displayName, tiers);
   }

   public boolean trackBlockBreak() {
      return this.trackBlockBreak;
   }

   public boolean trackMobKills() {
      return this.trackMobKills;
   }

   public boolean trackFishing() {
      return this.trackFishing;
   }

   public boolean tierRewardsEnabled() {
      return this.tierRewardsEnabled;
   }

   public boolean remindOnJoin() {
      return this.remindOnJoin;
   }

   public int remindIntervalMinutes() {
      return this.remindIntervalMinutes;
   }

   /** Karma awarded for claiming a completed level (1-based). */
   public long karmaForLevel(int level) {
      if (level < 1 || level > this.karmaPerLevel.length) {
         return 0L;
      }
      return this.karmaPerLevel[level - 1];
   }

   public CollectionDefinition getDefinition(String id) {
      return this.definitionsById.get(id);
   }

   public Map<String, CollectionDefinition> getDefinitionsById() {
      return this.definitionsById;
   }

   public List<CollectionDefinition> getDefinitions(CollectionCategory category) {
      return this.definitionsByCategory.getOrDefault(category, List.of());
   }

   public int totalCollections() {
      return this.definitionsById.size();
   }
}
