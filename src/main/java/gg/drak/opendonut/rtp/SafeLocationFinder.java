package gg.drak.opendonut.rtp;

import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import lombok.experimental.UtilityClass;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldBorder;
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

    static CompletableFuture<Location> find(RtpWorld config, int attempts) {
        World world = config.world();
        if (world == null) {
            return CompletableFuture.completedFuture(null);
        }
        CompletableFuture<Location> result = new CompletableFuture<>();
        attempt(world, config, attempts, result);
        return result;
    }

    private static void attempt(World world, RtpWorld config, int remaining, CompletableFuture<Location> result) {
        if (remaining <= 0) {
            result.complete(null);
            return;
        }
        int[] xz = pick(world, config);
        world.getChunkAtAsync(xz[0] >> 4, xz[1] >> 4, true).whenComplete((chunk, error) -> {
            if (error != null || chunk == null) {
                attempt(world, config, remaining - 1, result);
                return;
            }
            Location found = check(world, config, xz[0], xz[1]);
            if (found != null) {
                result.complete(found);
            } else {
                attempt(world, config, remaining - 1, result);
            }
        });
    }

    private static int[] pick(World world, RtpWorld config) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int centerX = config.centerX();
        int centerZ = config.centerZ();
        int max = config.maxRadius();
        if (config.useWorldBorder()) {
            WorldBorder border = world.getWorldBorder();
            centerX = border.getCenter().getBlockX();
            centerZ = border.getCenter().getBlockZ();
            max = (int) Math.max(1, border.getSize() / 2 - 16);
        }
        int min = Math.min(config.minRadius(), max - 1);
        if (config.circle()) {
            double angle = random.nextDouble() * Math.PI * 2;
            double distance = Math.sqrt(random.nextDouble() * (max * (double) max - min * (double) min) + min * (double) min);
            return new int[]{centerX + (int) (Math.cos(angle) * distance), centerZ + (int) (Math.sin(angle) * distance)};
        }
        int x;
        int z;
        do {
            x = random.nextInt(-max, max + 1);
            z = random.nextInt(-max, max + 1);
        } while (Math.abs(x) < min && Math.abs(z) < min);
        return new int[]{centerX + x, centerZ + z};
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
            String key = biome.key().value();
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
                && feet.isPassable() && !feet.isLiquid() && !UNSAFE_FLOOR.contains(feet.getType())
                && head.isPassable() && !head.isLiquid();
    }
}
