package gg.drak.opendonut.collections;

import gg.drak.opendonut.DonutSMPCore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Material;

public final class CollectionsConfig {
   private static final String ROOT = "collections.";

   private final boolean trackBlockBreak;
   private final boolean trackMobKills;
   private final boolean trackFishing;
   private final Map<String, CollectionDefinition> definitionsById;
   private final Map<CollectionCategory, List<CollectionDefinition>> definitionsByCategory;

   private CollectionsConfig(
      boolean trackBlockBreak,
      boolean trackMobKills,
      boolean trackFishing,
      Map<String, CollectionDefinition> definitionsById,
      Map<CollectionCategory, List<CollectionDefinition>> definitionsByCategory
   ) {
      this.trackBlockBreak = trackBlockBreak;
      this.trackMobKills = trackMobKills;
      this.trackFishing = trackFishing;
      this.definitionsById = definitionsById;
      this.definitionsByCategory = definitionsByCategory;
   }

   public static CollectionsConfig load() {
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      boolean trackBlockBreak = plugin.getConfig().getBoolean(ROOT + "track-block-break", true);
      boolean trackMobKills = plugin.getConfig().getBoolean(ROOT + "track-mob-kills", true);
      boolean trackFishing = plugin.getConfig().getBoolean(ROOT + "track-fishing", true);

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

      return new CollectionsConfig(trackBlockBreak, trackMobKills, trackFishing, Collections.unmodifiableMap(byId), byCategory);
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
         def("diamond", CollectionCategory.MINING, Material.DIAMOND, "Diamond", tiers),
         def("emerald", CollectionCategory.MINING, Material.EMERALD, "Emerald", tiers),
         def("redstone", CollectionCategory.MINING, Material.REDSTONE, "Redstone", tiers),
         def("lapis", CollectionCategory.MINING, Material.LAPIS_LAZULI, "Lapis Lazuli", tiers),
         def("quartz", CollectionCategory.MINING, Material.QUARTZ, "Nether Quartz", tiers),
         def("obsidian", CollectionCategory.MINING, Material.OBSIDIAN, "Obsidian", tiers),
         def("netherrack", CollectionCategory.MINING, Material.NETHERRACK, "Netherrack", tiers),
         def("end_stone", CollectionCategory.MINING, Material.END_STONE, "End Stone", tiers),
         def("glowstone", CollectionCategory.MINING, Material.GLOWSTONE_DUST, "Glowstone", tiers),
         def("gravel", CollectionCategory.MINING, Material.GRAVEL, "Gravel", tiers),
         def("sand", CollectionCategory.MINING, Material.SAND, "Sand", tiers),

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

         def("cod", CollectionCategory.FISHING, Material.COD, "Raw Cod", tiers),
         def("salmon", CollectionCategory.FISHING, Material.SALMON, "Raw Salmon", tiers),
         def("tropical_fish", CollectionCategory.FISHING, Material.TROPICAL_FISH, "Tropical Fish", tiers),
         def("pufferfish", CollectionCategory.FISHING, Material.PUFFERFISH, "Pufferfish", tiers),
         def("lily_pad", CollectionCategory.FISHING, Material.LILY_PAD, "Lily Pad", tiers),
         def("ink_sac", CollectionCategory.FISHING, Material.INK_SAC, "Ink Sac", tiers),
         def("clay", CollectionCategory.FISHING, Material.CLAY_BALL, "Clay", tiers),
         def("prismarine_shard", CollectionCategory.FISHING, Material.PRISMARINE_SHARD, "Prismarine Shard", tiers),
         def("sponge", CollectionCategory.FISHING, Material.SPONGE, "Sponge", tiers)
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
