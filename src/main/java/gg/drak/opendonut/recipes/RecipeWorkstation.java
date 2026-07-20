package gg.drak.opendonut.recipes;

import org.bukkit.Material;

public enum RecipeWorkstation {
   CRAFTING("Crafting Table", Material.CRAFTING_TABLE, "#FFED6A"),
   FURNACE("Furnace", Material.FURNACE, "#C0C0C0"),
   BLAST_FURNACE("Blast Furnace", Material.BLAST_FURNACE, "#FF5555"),
   SMOKER("Smoker", Material.SMOKER, "#FFAA00"),
   CAMPFIRE("Campfire", Material.CAMPFIRE, "#FFCC66"),
   STONECUTTER("Stonecutter", Material.STONECUTTER, "#AAAAAA"),
   SMITHING("Smithing Table", Material.SMITHING_TABLE, "#55FFFF"),
   OTHER("Other", Material.KNOWLEDGE_BOOK, "#BBBBBB");

   private final String displayName;
   private final Material icon;
   private final String accentColor;

   RecipeWorkstation(String displayName, Material icon, String accentColor) {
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
