package gg.drak.opendonut.progression;

import org.bukkit.Material;

public enum SkillType {
   MINING("Mining", Material.IRON_PICKAXE),
   FARMING("Farming", Material.IRON_HOE),
   COMBAT("Combat", Material.IRON_SWORD),
   FISHING("Fishing", Material.FISHING_ROD),
   FORAGING("Foraging", Material.IRON_AXE),
   ENCHANTING("Enchanting", Material.ENCHANTING_TABLE),
   CRAFTING("Crafting", Material.CRAFTING_TABLE),
   EXCAVATION("Excavation", Material.IRON_SHOVEL),
   ARCHERY("Archery", Material.BOW);

   private final String displayName;
   private final Material icon;

   SkillType(String displayName, Material icon) {
      this.displayName = displayName;
      this.icon = icon;
   }

   public String getDisplayName() {
      return this.displayName;
   }

   public Material getIcon() {
      return this.icon;
   }
}
