package gg.drak.opendonut.serversettings;

import org.bukkit.Material;

public record ServerSetting(
   String path,
   String displayName,
   String description,
   Material icon,
   Category category,
   boolean defaultValue
) {
   public enum Category {
      FEATURES("Feature Toggles", Material.COMMAND_BLOCK, "#FF5555"),
      PROGRESSION("Progression", Material.NETHER_STAR, "#FFD700"),
      COLLECTIONS("Collections", Material.BOOK, "#FFED6A"),
      WORTH("Worth / Sell", Material.GOLD_INGOT, "#FFAA00"),
      CHAT("Chat", Material.OAK_SIGN, "#38C1FC"),
      MISC("Misc", Material.COMPARATOR, "#AAAAAA");

      private final String displayName;
      private final Material icon;
      private final String accent;

      Category(String displayName, Material icon, String accent) {
         this.displayName = displayName;
         this.icon = icon;
         this.accent = accent;
      }

      public String displayName() {
         return this.displayName;
      }

      public Material icon() {
         return this.icon;
      }

      public String accent() {
         return this.accent;
      }
   }
}
