package gg.drak.opendonut.shop.virtual;

public final class StockOptions {
   private boolean enabled;
   private int capacity = -1;
   private int restockMin;
   private int restockMax;
   private int restockSeconds;

   public boolean enabled() {
      return this.enabled;
   }

   public void setEnabled(boolean enabled) {
      this.enabled = enabled;
   }

   public int capacity() {
      return this.capacity;
   }

   public void setCapacity(int capacity) {
      this.capacity = capacity;
   }

   public int restockMin() {
      return this.restockMin;
   }

   public void setRestockMin(int restockMin) {
      this.restockMin = restockMin;
   }

   public int restockMax() {
      return this.restockMax;
   }

   public void setRestockMax(int restockMax) {
      this.restockMax = restockMax;
   }

   public int restockSeconds() {
      return this.restockSeconds;
   }

   public void setRestockSeconds(int restockSeconds) {
      this.restockSeconds = restockSeconds;
   }

   public StockOptions copy() {
      StockOptions copy = new StockOptions();
      copy.enabled = this.enabled;
      copy.capacity = this.capacity;
      copy.restockMin = this.restockMin;
      copy.restockMax = this.restockMax;
      copy.restockSeconds = this.restockSeconds;
      return copy;
   }
}
