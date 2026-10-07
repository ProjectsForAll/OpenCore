package gg.drak.opendonut.toggles;

import lombok.experimental.UtilityClass;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;

/** Detects a finished vanilla wither build: a T of four soul sand/soil topped by three skulls. */
@UtilityClass
public class WitherStructure {
    private static final BlockFace[] AXES = {BlockFace.NORTH, BlockFace.EAST};

    public static boolean isWitherPart(Material material) {
        return isSoul(material) || isSkull(material);
    }

    /** Whether some wither build within two blocks of {@code placed} is complete. */
    public static boolean isCompleteNear(Block placed) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    Block candidate = placed.getRelative(dx, dy, dz);
                    if (isSkull(candidate.getType()) && completeAround(candidate)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean completeAround(Block centerSkull) {
        Block body = centerSkull.getRelative(BlockFace.DOWN);
        if (!isSoul(body.getType()) || !isSoul(body.getRelative(BlockFace.DOWN).getType())) {
            return false;
        }
        for (BlockFace axis : AXES) {
            BlockFace other = axis.getOppositeFace();
            if (isSoul(body.getRelative(axis).getType()) && isSoul(body.getRelative(other).getType())
                    && isSkull(centerSkull.getRelative(axis).getType()) && isSkull(centerSkull.getRelative(other).getType())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSoul(Material material) {
        return material == Material.SOUL_SAND || material == Material.SOUL_SOIL;
    }

    private static boolean isSkull(Material material) {
        return material == Material.WITHER_SKELETON_SKULL || material == Material.WITHER_SKELETON_WALL_SKULL;
    }
}
