package gg.drak.opendonut.progression;

public enum ProgressionStatType {
   BROKEN_BLOCKS(1.0D),
   PLACED_BLOCKS(0.5D),
   KILLS(5.0D),
   MOB_KILLS(2.0D),
   FISH_CAUGHT(10.0D),
   ITEMS_ENCHANTED(1.5D),
   CHAT_MESSAGES(0.5D),
   ITEMS_CRAFTED(10.0D),
   JOINS(0.5D);

   private final double weight;

   ProgressionStatType(double weight) {
      this.weight = weight;
   }

   public double getWeight() {
      return this.weight;
   }
}
