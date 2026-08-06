package gg.drak.opendonut.progression;

import java.util.Locale;
import org.bukkit.Material;

public enum ProgressionStatType {
   BROKEN_BLOCKS(1.0D, "Broken Blocks", Material.IRON_PICKAXE),
   PLACED_BLOCKS(0.5D, "Placed Blocks", Material.GRASS_BLOCK),
   KILLS(5.0D, "Player Kills", Material.DIAMOND_SWORD),
   MOB_KILLS(2.0D, "Mob Kills", Material.ZOMBIE_HEAD),
   FISH_CAUGHT(10.0D, "Fish Caught", Material.FISHING_ROD),
   ITEMS_ENCHANTED(1.5D, "Items Enchanted", Material.ENCHANTING_TABLE),
   CHAT_MESSAGES(0.5D, "Chat Messages", Material.OAK_SIGN),
   ITEMS_CRAFTED(10.0D, "Items Crafted", Material.CRAFTING_TABLE),
   JOINS(0.5D, "Joins", Material.OAK_DOOR),
   LEAVES(0.5D, "Leaves", Material.IRON_DOOR),
   ELYTRA_FLIGHT(1.0D, "Elytra Flight", Material.ELYTRA),
   WALKING(1.0D, "Walking", Material.LEATHER_BOOTS),
   SWIMMING(1.0D, "Swimming", Material.WATER_BUCKET),
   ITEMS_PICKED_UP(0.5D, "Items Picked Up", Material.HOPPER),
   ITEMS_DROPPED(0.5D, "Items Dropped", Material.DROPPER);

   private final double defaultWeight;
   private final String displayName;
   private final Material icon;

   ProgressionStatType(double defaultWeight, String displayName, Material icon) {
      this.defaultWeight = defaultWeight;
      this.displayName = displayName;
      this.icon = icon;
   }

   /** Default weight when {@code progression.yml} has no override. */
   public double getDefaultWeight() {
      return this.defaultWeight;
   }

   /** Effective weight from {@code progression.yml} (falls back to default). */
   public double getWeight() {
      return ProgressionConfig.get().getWeight(this);
   }

   public String getDisplayName() {
      return this.displayName;
   }

   public Material getIcon() {
      return this.icon;
   }

   public String getConfigKey() {
      return this.name().toLowerCase(Locale.ROOT);
   }

   /**
    * Stats with no faithful vanilla Minecraft statistic — always tracked in OpenDonut storage,
    * even when {@code progression.use-vanilla-stats} is enabled.
    */
   public boolean isAlwaysTracked() {
      return this == CHAT_MESSAGES || this == JOINS || this == LEAVES;
   }

   public static ProgressionStatType fromArg(String raw) {
      if (raw == null || raw.isBlank()) {
         return null;
      }
      String key = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_');
      for (ProgressionStatType type : values()) {
         if (type.name().equalsIgnoreCase(key)
            || type.getConfigKey().equals(key)
            || type.getDisplayName().equalsIgnoreCase(raw.trim())) {
            return type;
         }
      }
      return null;
   }
}
