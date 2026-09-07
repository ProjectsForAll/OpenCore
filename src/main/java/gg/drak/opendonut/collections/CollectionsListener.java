package gg.drak.opendonut.collections;

import java.util.HashMap;
import java.util.Map;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;

public final class CollectionsListener implements Listener {
   private static final Map<Material, String> BLOCK_COLLECTIONS = buildBlockCollections();
   private static final Map<Material, String> DROP_COLLECTIONS = buildDropCollections();
   private static final Map<Material, String> FISH_COLLECTIONS = buildFishCollections();
   private static final Map<Material, String> BUCKET_COLLECTIONS = buildBucketCollections();

   private final CollectionsService service;

   public CollectionsListener(CollectionsService service, CollectionsConfig config) {
      this.service = service;
   }

   public static Map<Material, String> blockCollections() {
      return BLOCK_COLLECTIONS;
   }

   public static Map<Material, String> dropCollections() {
      return DROP_COLLECTIONS;
   }

   public static Map<Material, String> fishCollections() {
      return FISH_COLLECTIONS;
   }

   public static Map<Material, String> bucketCollections() {
      return BUCKET_COLLECTIONS;
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onBlockBreak(BlockBreakEvent event) {
      if (!this.service.getConfig().trackBlockBreak()) {
         return;
      }
      if (gg.drak.opendonut.stats.VanillaStatsConfig.useCollectionsVanillaStats()) {
         return;
      }

      Player player = event.getPlayer();
      if (!isSurvivalPlayer(player)) {
         return;
      }

      String collectionId = BLOCK_COLLECTIONS.get(event.getBlock().getType());
      if (collectionId == null) {
         return;
      }

      if (requiresMaturity(event.getBlock().getType()) && !isFullyGrown(event)) {
         return;
      }

      long amount = resolveBlockAmount(event);
      this.service.increment(player, collectionId, amount);
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onEntityDeath(EntityDeathEvent event) {
      if (!this.service.getConfig().trackMobKills()) {
         return;
      }
      if (gg.drak.opendonut.stats.VanillaStatsConfig.useCollectionsVanillaStats()) {
         return;
      }

      Player killer = event.getEntity().getKiller();
      if (!isSurvivalPlayer(killer)) {
         return;
      }

      for (ItemStack drop : event.getDrops()) {
         if (drop == null || drop.getType().isAir()) {
            continue;
         }

         String collectionId = DROP_COLLECTIONS.get(drop.getType());
         if (collectionId != null) {
            this.service.increment(killer, collectionId, drop.getAmount());
         }
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onPlayerFish(PlayerFishEvent event) {
      if (!this.service.getConfig().trackFishing()) {
         return;
      }
      if (gg.drak.opendonut.stats.VanillaStatsConfig.useCollectionsVanillaStats()) {
         return;
      }

      if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH) {
         return;
      }

      Player player = event.getPlayer();
      if (!isSurvivalPlayer(player) || event.getCaught() == null) {
         return;
      }

      if (!(event.getCaught() instanceof org.bukkit.entity.Item caughtItem)) {
         return;
      }

      ItemStack stack = caughtItem.getItemStack();
      if (stack == null || stack.getType().isAir()) {
         return;
      }

      String collectionId = FISH_COLLECTIONS.get(stack.getType());
      if (collectionId != null) {
         this.service.increment(player, collectionId, stack.getAmount());
      }
   }

   @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
   public void onBucketFill(PlayerBucketFillEvent event) {
      if (!this.service.getConfig().trackBlockBreak()) {
         return;
      }
      if (gg.drak.opendonut.stats.VanillaStatsConfig.useCollectionsVanillaStats()) {
         return;
      }

      Player player = event.getPlayer();
      if (!isSurvivalPlayer(player)) {
         return;
      }

      ItemStack filled = event.getItemStack();
      if (filled == null || filled.getType().isAir()) {
         return;
      }

      String collectionId = BUCKET_COLLECTIONS.get(filled.getType());
      if (collectionId != null) {
         this.service.increment(player, collectionId, 1L);
      }
   }

   private static boolean isSurvivalPlayer(Player player) {
      if (player == null) {
         return false;
      }
      GameMode mode = player.getGameMode();
      return mode != GameMode.CREATIVE && mode != GameMode.SPECTATOR;
   }

   private static boolean requiresMaturity(Material material) {
      return switch (material) {
         case WHEAT, CARROTS, POTATOES, BEETROOTS, NETHER_WART, COCOA -> true;
         default -> false;
      };
   }

   private static boolean isFullyGrown(BlockBreakEvent event) {
      if (!(event.getBlock().getBlockData() instanceof Ageable ageable)) {
         return true;
      }
      return ageable.getAge() >= ageable.getMaximumAge();
   }

   private static long resolveBlockAmount(BlockBreakEvent event) {
      Material type = event.getBlock().getType();
      if (type == Material.MELON || type == Material.PUMPKIN) {
         return 1L;
      }
      if (type == Material.COCOA) {
         return 1L;
      }
      return 1L;
   }

   private static Map<Material, String> buildBlockCollections() {
      HashMap<Material, String> map = new HashMap<>();

      putAll(map, "wheat", Material.WHEAT);
      putAll(map, "carrot", Material.CARROTS);
      putAll(map, "potato", Material.POTATOES);
      putAll(map, "pumpkin", Material.PUMPKIN);
      putAll(map, "melon", Material.MELON);
      putAll(map, "sugar_cane", Material.SUGAR_CANE);
      putAll(map, "cactus", Material.CACTUS);
      putAll(map, "cocoa", Material.COCOA);
      putAll(map, "nether_wart", Material.NETHER_WART);
      putAll(map, "bamboo", Material.BAMBOO, Material.BAMBOO_SAPLING);

      putAll(map, "cobble", Material.STONE, Material.COBBLESTONE, Material.DEEPSLATE, Material.COBBLED_DEEPSLATE, Material.ANDESITE, Material.DIORITE, Material.GRANITE, Material.TUFF);
      putAll(map, "coal", Material.COAL_ORE, Material.DEEPSLATE_COAL_ORE);
      putAll(map, "iron", Material.IRON_ORE, Material.DEEPSLATE_IRON_ORE);
      putAll(map, "gold", Material.GOLD_ORE, Material.DEEPSLATE_GOLD_ORE, Material.NETHER_GOLD_ORE);
      putAll(map, "copper", Material.COPPER_ORE, Material.DEEPSLATE_COPPER_ORE);
      putAll(map, "diamond", Material.DIAMOND_ORE, Material.DEEPSLATE_DIAMOND_ORE);
      putAll(map, "emerald", Material.EMERALD_ORE, Material.DEEPSLATE_EMERALD_ORE);
      putAll(map, "redstone", Material.REDSTONE_ORE, Material.DEEPSLATE_REDSTONE_ORE);
      putAll(map, "lapis", Material.LAPIS_ORE, Material.DEEPSLATE_LAPIS_ORE);
      putAll(map, "quartz", Material.NETHER_QUARTZ_ORE);
      putAll(
         map,
         "amethyst",
         Material.AMETHYST_BLOCK,
         Material.AMETHYST_CLUSTER,
         Material.LARGE_AMETHYST_BUD,
         Material.MEDIUM_AMETHYST_BUD,
         Material.SMALL_AMETHYST_BUD
      );
      putAll(map, "obsidian", Material.OBSIDIAN, Material.CRYING_OBSIDIAN);
      putAll(map, "netherrack", Material.NETHERRACK);
      putAll(map, "soul_sand", Material.SOUL_SAND, Material.SOUL_SOIL);
      putAll(map, "basalt", Material.BASALT, Material.SMOOTH_BASALT);
      putAll(map, "blackstone", Material.BLACKSTONE, Material.GILDED_BLACKSTONE);
      putAll(map, "magma_block", Material.MAGMA_BLOCK);
      putAll(map, "end_stone", Material.END_STONE);
      putAll(map, "glowstone", Material.GLOWSTONE);
      putAll(map, "gravel", Material.GRAVEL);
      putAll(map, "sand", Material.SAND, Material.RED_SAND);
      putAll(
         map,
         "dirt",
         Material.DIRT,
         Material.GRASS_BLOCK,
         Material.DIRT_PATH,
         Material.COARSE_DIRT,
         Material.ROOTED_DIRT,
         Material.PODZOL,
         Material.MYCELIUM
      );

      putAll(map, "oak_log", Material.OAK_LOG, Material.OAK_WOOD, Material.STRIPPED_OAK_LOG, Material.STRIPPED_OAK_WOOD);
      putAll(map, "birch_log", Material.BIRCH_LOG, Material.BIRCH_WOOD, Material.STRIPPED_BIRCH_LOG, Material.STRIPPED_BIRCH_WOOD);
      putAll(map, "spruce_log", Material.SPRUCE_LOG, Material.SPRUCE_WOOD, Material.STRIPPED_SPRUCE_LOG, Material.STRIPPED_SPRUCE_WOOD);
      putAll(map, "jungle_log", Material.JUNGLE_LOG, Material.JUNGLE_WOOD, Material.STRIPPED_JUNGLE_LOG, Material.STRIPPED_JUNGLE_WOOD);
      putAll(map, "acacia_log", Material.ACACIA_LOG, Material.ACACIA_WOOD, Material.STRIPPED_ACACIA_LOG, Material.STRIPPED_ACACIA_WOOD);
      putAll(map, "dark_oak_log", Material.DARK_OAK_LOG, Material.DARK_OAK_WOOD, Material.STRIPPED_DARK_OAK_LOG, Material.STRIPPED_DARK_OAK_WOOD);
      putAll(
         map,
         "mangrove_log",
         Material.MANGROVE_LOG,
         Material.MANGROVE_WOOD,
         Material.STRIPPED_MANGROVE_LOG,
         Material.STRIPPED_MANGROVE_WOOD
      );
      putAll(
         map,
         "cherry_log",
         Material.CHERRY_LOG,
         Material.CHERRY_WOOD,
         Material.STRIPPED_CHERRY_LOG,
         Material.STRIPPED_CHERRY_WOOD
      );
      putAll(
         map,
         "crimson_stem",
         Material.CRIMSON_STEM,
         Material.CRIMSON_HYPHAE,
         Material.STRIPPED_CRIMSON_STEM,
         Material.STRIPPED_CRIMSON_HYPHAE
      );
      putAll(
         map,
         "warped_stem",
         Material.WARPED_STEM,
         Material.WARPED_HYPHAE,
         Material.STRIPPED_WARPED_STEM,
         Material.STRIPPED_WARPED_HYPHAE
      );
      putAll(
         map,
         "leaves",
         Material.OAK_LEAVES,
         Material.BIRCH_LEAVES,
         Material.SPRUCE_LEAVES,
         Material.JUNGLE_LEAVES,
         Material.ACACIA_LEAVES,
         Material.DARK_OAK_LEAVES,
         Material.MANGROVE_LEAVES,
         Material.CHERRY_LEAVES,
         Material.AZALEA_LEAVES,
         Material.FLOWERING_AZALEA_LEAVES,
         Material.PALE_OAK_LEAVES
      );

      return Map.copyOf(map);
   }

   private static Map<Material, String> buildDropCollections() {
      HashMap<Material, String> map = new HashMap<>();
      putAll(map, "rotten_flesh", Material.ROTTEN_FLESH);
      putAll(map, "bone", Material.BONE);
      putAll(map, "string", Material.STRING);
      putAll(map, "spider_eye", Material.SPIDER_EYE);
      putAll(map, "gunpowder", Material.GUNPOWDER);
      putAll(map, "ender_pearl", Material.ENDER_PEARL);
      putAll(map, "blaze_rod", Material.BLAZE_ROD);
      putAll(map, "ghast_tear", Material.GHAST_TEAR);
      putAll(map, "slime_ball", Material.SLIME_BALL);
      putAll(map, "magma_cream", Material.MAGMA_CREAM);
      putAll(map, "chicken", Material.CHICKEN);
      putAll(map, "pork", Material.PORKCHOP);
      putAll(map, "beef", Material.BEEF);
      putAll(map, "mutton", Material.MUTTON);
      putAll(map, "rabbit", Material.RABBIT);
      putAll(map, "leather", Material.LEATHER);
      putAll(map, "feather", Material.FEATHER);
      return Map.copyOf(map);
   }

   private static Map<Material, String> buildFishCollections() {
      HashMap<Material, String> map = new HashMap<>();
      putAll(map, "cod", Material.COD);
      putAll(map, "salmon", Material.SALMON);
      putAll(map, "tropical_fish", Material.TROPICAL_FISH);
      putAll(map, "pufferfish", Material.PUFFERFISH);
      putAll(map, "lily_pad", Material.LILY_PAD);
      putAll(map, "ink_sac", Material.INK_SAC);
      // Vanilla represents clay drops as clay balls, while custom fishing
      // loot commonly uses the placeable clay block item.
      putAll(map, "clay", Material.CLAY_BALL, Material.CLAY);
      putAll(map, "prismarine_shard", Material.PRISMARINE_SHARD);
      putAll(map, "sponge", Material.SPONGE);
      return Map.copyOf(map);
   }

   private static Map<Material, String> buildBucketCollections() {
      HashMap<Material, String> map = new HashMap<>();
      putAll(map, "water_bucket", Material.WATER_BUCKET);
      putAll(map, "lava_bucket", Material.LAVA_BUCKET);
      return Map.copyOf(map);
   }

   private static void putAll(Map<Material, String> map, String collectionId, Material... materials) {
      for (Material material : materials) {
         map.put(material, collectionId);
      }
   }
}
