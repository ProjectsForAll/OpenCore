package gg.drak.opendonut.collections;

import org.bukkit.Material;

public enum CollectionCategory {
   FARMING("Farming", Material.WHEAT, "#FFCC00"),
   MINING("Mining", Material.COBBLESTONE, "#C0C0C0"),
   COMBAT("Combat", Material.BONE, "#FF5555"),
   FORAGING("Foraging", Material.OAK_LOG, "#55FF55"),
   FISHING("Fishing", Material.COD, "#55FFFF"),
   BOSS("Boss", Material.DRAGON_HEAD, "#AA00AA");

   private final String displayName;
   private final Material icon;
   private final String accentColor;

   CollectionCategory(String displayName, Material icon, String accentColor) {
      this.displayName = displayName;
      this.icon = icon;
      this.accentColor = accentColor;
   }

   public String displayName() {
      return this.displayName;
   }

   public Material icon() {
      return this.icon;
   }

   public String accentColor() {
      return this.accentColor;
   }
}
