package gg.drak.opendonut.shop.virtual;

public final class LimitOptions {
   private boolean enabled;
   private int buyLimit = -1;
   private int sellLimit = -1;
   private int resetSeconds;

   public boolean enabled() {
      return this.enabled;
   }

   public void setEnabled(boolean enabled) {
      this.enabled = enabled;
   }

   public int buyLimit() {
      return this.buyLimit;
   }

   public void setBuyLimit(int buyLimit) {
      this.buyLimit = buyLimit;
   }

   public int sellLimit() {
      return this.sellLimit;
   }

   public void setSellLimit(int sellLimit) {
      this.sellLimit = sellLimit;
   }

   public int resetSeconds() {
      return this.resetSeconds;
   }

   public void setResetSeconds(int resetSeconds) {
      this.resetSeconds = resetSeconds;
   }

   public LimitOptions copy() {
      LimitOptions copy = new LimitOptions();
      copy.enabled = this.enabled;
      copy.buyLimit = this.buyLimit;
      copy.sellLimit = this.sellLimit;
      copy.resetSeconds = this.resetSeconds;
      return copy;
   }
}
