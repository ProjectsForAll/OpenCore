package gg.drak.opendonut.collections;

import org.bukkit.Material;

public record CollectionDefinition(
   String id,
   CollectionCategory category,
   Material icon,
   String displayName,
   long[] tiers
) {
   public static final long[] DEFAULT_TIERS = {
      50L, 100L, 250L, 500L, 1_000L, 2_500L, 5_000L, 10_000L, 25_000L, 50_000L
   };

   public int getTier(long amount) {
      int tier = 0;
      for (long threshold : this.tiers) {
         if (amount >= threshold) {
            tier++;
         } else {
            break;
         }
      }
      return tier;
   }

   public boolean isMaxed(long amount) {
      return this.tiers.length > 0 && amount >= this.tiers[this.tiers.length - 1];
   }

   public long getNextThreshold(long amount) {
      for (long threshold : this.tiers) {
         if (amount < threshold) {
            return threshold;
         }
      }
      return this.tiers[this.tiers.length - 1];
   }

   public long getTierThreshold(int tierIndex) {
      if (tierIndex < 1 || tierIndex > this.tiers.length) {
         return 0L;
      }
      return this.tiers[tierIndex - 1];
   }
}
