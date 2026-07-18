package gg.drak.opendonut.progression;

import org.bukkit.Material;
import org.bukkit.Tag;

final class ProgressionSkillMapper {
   private ProgressionSkillMapper() {
   }

   static SkillType resolveBreakSkill(Material material) {
      if (material == null || material.isAir()) {
         return null;
      }
      if (isFarming(material)) {
         return SkillType.FARMING;
      }
      if (Tag.MINEABLE_PICKAXE.isTagged(material)) {
         return SkillType.MINING;
      }
      if (Tag.MINEABLE_AXE.isTagged(material)) {
         return SkillType.FORAGING;
      }
      if (Tag.MINEABLE_SHOVEL.isTagged(material)) {
         return SkillType.EXCAVATION;
      }
      return null;
   }

   static SkillType resolvePlaceSkill(Material material) {
      if (material == null || material.isAir()) {
         return null;
      }
      if (isFarming(material)) {
         return SkillType.FARMING;
      }
      if (Tag.MINEABLE_SHOVEL.isTagged(material)) {
         return SkillType.EXCAVATION;
      }
      return null;
   }

   private static boolean isFarming(Material material) {
      return switch (material) {
         case WHEAT,
              CARROTS,
              POTATOES,
              BEETROOTS,
              NETHER_WART,
              COCOA,
              SUGAR_CANE,
              CACTUS,
              PUMPKIN,
              MELON,
              SWEET_BERRY_BUSH,
              CAVE_VINES,
              CAVE_VINES_PLANT -> true;
         default -> Tag.CROPS.isTagged(material) || Tag.SAPLINGS.isTagged(material);
      };
   }
}
