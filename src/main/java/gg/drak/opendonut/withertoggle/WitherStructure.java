package gg.drak.opendonut.withertoggle;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;

/**
 * Detects a completed vanilla wither spawn footprint (4 soul sand/soil + 3 skulls).
 */
public final class WitherStructure {
   private static final BlockFace[] CARDINALS = {
      BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST
   };

   private WitherStructure() {
   }

   public static boolean isWitherRelated(Material material) {
      return isSoul(material) || isSkull(material);
   }

   public static boolean isCompleteNear(Block placed) {
      if (placed == null) {
         return false;
      }
      // Check every possible center skull position around the placed block.
      for (int dx = -2; dx <= 2; dx++) {
         for (int dy = -2; dy <= 2; dy++) {
            for (int dz = -2; dz <= 2; dz++) {
               Block candidate = placed.getRelative(dx, dy, dz);
               if (isSkull(candidate.getType()) && formsWitherAtCenterSkull(candidate)) {
                  return true;
               }
            }
         }
      }
      return false;
   }

   private static boolean formsWitherAtCenterSkull(Block centerSkull) {
      Block below = centerSkull.getRelative(BlockFace.DOWN);
      if (!isSoul(below.getType())) {
         return false;
      }
      Block foot = below.getRelative(BlockFace.DOWN);
      if (!isSoul(foot.getType())) {
         return false;
      }

      for (BlockFace facing : CARDINALS) {
         BlockFace opposite = facing.getOppositeFace();
         Block armA = below.getRelative(facing);
         Block armB = below.getRelative(opposite);
         Block skullA = centerSkull.getRelative(facing);
         Block skullB = centerSkull.getRelative(opposite);
         if (isSoul(armA.getType())
            && isSoul(armB.getType())
            && isSkull(skullA.getType())
            && isSkull(skullB.getType())
            && isSkull(centerSkull.getType())) {
            return true;
         }
      }
      return false;
   }

   private static boolean isSoul(Material material) {
      return material == Material.SOUL_SAND || material == Material.SOUL_SOIL;
   }

   private static boolean isSkull(Material material) {
      return material == Material.WITHER_SKELETON_SKULL
         || material == Material.WITHER_SKELETON_WALL_SKULL;
   }
}
