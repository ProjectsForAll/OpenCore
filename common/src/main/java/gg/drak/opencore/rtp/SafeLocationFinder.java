package gg.drak.opencore.rtp;

import gg.drak.opencore.util.Compat;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import lombok.experimental.UtilityClass;
import org.bukkit.Chunk;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Biome;

/**
 * Finds a safe random location. Each attempt loads its chunk asynchronously and checks
 * the column once the chunk is ready, so the search never blocks the server on
 * generation. Up to {@code attempts} candidates are tried.
 */
@UtilityClass
class SafeLocationFinder {
    private static final Set<Material> UNSAFE_FLOOR = Set.of(
            Material.LAVA, Material.WATER, Material.FIRE, Material.SOUL_FIRE, Material.CACTUS, Material.MAGMA_BLOCK,
            Material.POWDER_SNOW, Material.SWEET_BERRY_BUSH, Material.CAMPFIRE, Material.SOUL_CAMPFIRE,
            Material.POINTED_DRIPSTONE, Material.BEDROCK, Material.WITHER_ROSE, Material.KELP, Material.SEAGRASS,
            Material.TALL_SEAGRASS, Material.BUBBLE_COLUMN);
    /** Blocks that hurt a player standing in or on them, or carry them off to another world. */
    private static final Set<Material> HAZARDS = Set.of(
            Material.LAVA, Material.FIRE, Material.SOUL_FIRE, Material.CACTUS, Material.MAGMA_BLOCK,
            Material.POWDER_SNOW, Material.SWEET_BERRY_BUSH, Material.CAMPFIRE, Material.SOUL_CAMPFIRE,
            Material.WITHER_ROSE, Material.NETHER_PORTAL, Material.END_PORTAL, Material.END_GATEWAY);
    /** How far {@link #near} looks around a spot that is not safe itself. */
    private static final int NEAR_RADIUS = 5;

    /** A safe spot in {@code quadrant} of the destination, or null after {@code attempts} misses. */
    static CompletableFuture<Location> find(RtpWorld config, Quadrant quadrant, int attempts) {
        World world = config.world();
        if (world == null) {
            return CompletableFuture.completedFuture(null);
        }
        CompletableFuture<Location> result = new CompletableFuture<>();
        attempt(world, config, quadrant, attempts, result);
        return result;
    }

    /**
     * {@code spot} itself when it is safe to stand or swim there, else the closest safe place
     * around it, else the ground or water below it. Null when there is none.
     */
    static CompletableFuture<Location> near(Location spot) {
        World world = spot.getWorld();
        List<CompletableFuture<Chunk>> chunks = new ArrayList<>();
        for (int x = (spot.getBlockX() - NEAR_RADIUS) >> 4; x <= (spot.getBlockX() + NEAR_RADIUS) >> 4; x++) {
            for (int z = (spot.getBlockZ() - NEAR_RADIUS) >> 4; z <= (spot.getBlockZ() + NEAR_RADIUS) >> 4; z++) {
                chunks.add(Compat.chunkAtAsync(world, x, z));
            }
        }
        return CompletableFuture.allOf(chunks.toArray(CompletableFuture[]::new)).thenApply(ignored -> checkNear(world, spot));
    }

    private static Location checkNear(World world, Location spot) {
        int x = spot.getBlockX();
        int y = spot.getBlockY();
        int z = spot.getBlockZ();
        Block feet = world.getBlockAt(x, y, z);
        Block floor = world.getBlockAt(x, y - 1, z);
        if (clear(feet) && clear(world.getBlockAt(x, y + 1, z)) && !HAZARDS.contains(floor.getType())
                && (feet.getType() == Material.WATER || floor.getType().isSolid())) {
            return spot;
        }
        int[] closest = null;
        int closestDistance = Integer.MAX_VALUE;
        for (int dx = -NEAR_RADIUS; dx <= NEAR_RADIUS; dx++) {
            for (int dy = -NEAR_RADIUS; dy <= NEAR_RADIUS; dy++) {
                for (int dz = -NEAR_RADIUS; dz <= NEAR_RADIUS; dz++) {
                    int distance = dx * dx + dy * dy + dz * dz;
                    if (distance < closestDistance && standable(world, x + dx, y + dy - 1, z + dz)) {
                        closestDistance = distance;
                        closest = new int[]{x + dx, y + dy, z + dz};
                    }
                }
            }
        }
        if (closest != null) {
            return at(spot, closest[0], closest[1], closest[2]);
        }
        for (int below = y; below > world.getMinHeight(); below--) {
            Block block = world.getBlockAt(x, below, z);
            if (block.getType() == Material.WATER) {
                return at(spot, x, below, z);
            }
            if (!clear(block)) {
                return standable(world, x, below, z) ? at(spot, x, below + 1, z) : null;
            }
        }
        return null;
    }

    /** The middle of a block in {@code spot}'s world, facing the way {@code spot} does. */
    private static Location at(Location spot, int x, int y, int z) {
        return new Location(spot.getWorld(), x + 0.5D, y, z + 0.5D, spot.getYaw(), spot.getPitch());
    }

    private static boolean clear(Block block) {
        return block.isPassable() && !HAZARDS.contains(block.getType());
    }

    private static void attempt(World world, RtpWorld config, Quadrant quadrant, int remaining,
                                CompletableFuture<Location> result) {
        if (remaining <= 0) {
            result.complete(null);
            return;
        }
        int[] xz = quadrant.pick(config.originX(world), config.originZ(world), config.minRadius(),
                config.outerRadius(world), config.circle(), ThreadLocalRandom.current());
        Compat.chunkAtAsync(world, xz[0] >> 4, xz[1] >> 4).whenComplete((chunk, error) -> {
            if (error != null || chunk == null) {
                attempt(world, config, quadrant, remaining - 1, result);
                return;
            }
            Location found = check(world, config, xz[0], xz[1]);
            if (found != null) {
                result.complete(found);
            } else {
                attempt(world, config, quadrant, remaining - 1, result);
            }
        });
    }

    private static Location check(World world, RtpWorld config, int x, int z) {
        int top = Math.min(config.maxY(), world.getMaxHeight() - 2);
        int bottom = Math.max(config.minY(), world.getMinHeight());
        Integer floor;
        if (world.getEnvironment() == World.Environment.NETHER) {
            floor = scanDown(world, x, z, Math.min(top, 120), bottom);
        } else {
            int surface = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            floor = surface >= bottom && surface <= top && standable(world, x, surface, z) ? surface : null;
        }
        if (floor == null) {
            return null;
        }
        if (!config.biomes().isEmpty()) {
            Biome biome = world.getBiome(x, floor + 1, z);
            // Biome is an enum up to 1.21.2 and an interface after; Keyed is an interface on both.
            String key = ((org.bukkit.Keyed) biome).getKey().getKey();
            if (!config.biomes().contains(key)) {
                return null;
            }
        }
        return new Location(world, x + 0.5D, floor + 1, z + 0.5D);
    }

    /** The highest floor between {@code top} and {@code bottom} with two free blocks above it. */
    private static Integer scanDown(World world, int x, int z, int top, int bottom) {
        for (int y = top; y > bottom; y--) {
            if (standable(world, x, y, z)) {
                return y;
            }
        }
        return null;
    }

    private static boolean standable(World world, int x, int y, int z) {
        Block floor = world.getBlockAt(x, y, z);
        Block feet = world.getBlockAt(x, y + 1, z);
        Block head = world.getBlockAt(x, y + 2, z);
        return floor.getType().isSolid() && !UNSAFE_FLOOR.contains(floor.getType())
                && clear(feet) && !feet.isLiquid() && !UNSAFE_FLOOR.contains(feet.getType())
                && clear(head) && !head.isLiquid();
    }
}
