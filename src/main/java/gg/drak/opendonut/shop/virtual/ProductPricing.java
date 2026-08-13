package gg.drak.opendonut.shop.virtual;

import gg.drak.opendonut.shop.virtual.ShopEnums.PriceType;
import gg.drak.opendonut.shop.virtual.ShopEnums.RefreshType;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Bukkit;

public final class ProductPricing {
   public static final double DISABLED = -1.0D;

   private PriceType type = PriceType.FLAT;
   private double buy = DISABLED;
   private double sell = DISABLED;

   private double buyMin;
   private double buyMax;
   private double sellMin;
   private double sellMax;
   private RefreshType floatRefresh = RefreshType.INTERVAL;
   private int floatIntervalSeconds = 3600;
   private final Map<java.time.DayOfWeek, List<String>> floatTimes = new EnumMap<>(java.time.DayOfWeek.class);
   private boolean roundDecimals;

   private double buyStart;
   private double buyOffsetPercent;
   private double sellStart;
   private double sellOffsetPercent;
   private double minOffsetPercent = -50.0D;
   private double maxOffsetPercent = 100.0D;
   private int stabilizeIntervalSeconds = 3600;
   private double stabilizeAmountPercent = 10.0D;

   private double playersStart;
   private double playersOffsetPercent;
   private double playersMinOffset;
   private double playersMaxOffset = 50.0D;

   public PriceType type() {
      return this.type;
   }

   public void setType(PriceType type) {
      this.type = type == null ? PriceType.FLAT : type;
   }

   public double buy() {
      return this.buy;
   }

   public void setBuy(double buy) {
      this.buy = buy;
   }

   public double sell() {
      return this.sell;
   }

   public void setSell(double sell) {
      this.sell = sell;
   }

   public boolean canBuy() {
      return this.buy >= 0.0D;
   }

   public boolean canSell() {
      return this.sell >= 0.0D;
   }

   public double buyMin() {
      return this.buyMin;
   }

   public void setBuyMin(double buyMin) {
      this.buyMin = buyMin;
   }

   public double buyMax() {
      return this.buyMax;
   }

   public void setBuyMax(double buyMax) {
      this.buyMax = buyMax;
   }

   public double sellMin() {
      return this.sellMin;
   }

   public void setSellMin(double sellMin) {
      this.sellMin = sellMin;
   }

   public double sellMax() {
      return this.sellMax;
   }

   public void setSellMax(double sellMax) {
      this.sellMax = sellMax;
   }

   public RefreshType floatRefresh() {
      return this.floatRefresh;
   }

   public void setFloatRefresh(RefreshType floatRefresh) {
      this.floatRefresh = floatRefresh == null ? RefreshType.INTERVAL : floatRefresh;
   }

   public int floatIntervalSeconds() {
      return this.floatIntervalSeconds;
   }

   public void setFloatIntervalSeconds(int floatIntervalSeconds) {
      this.floatIntervalSeconds = Math.max(1, floatIntervalSeconds);
   }

   public Map<java.time.DayOfWeek, List<String>> floatTimes() {
      return this.floatTimes;
   }

   public boolean roundDecimals() {
      return this.roundDecimals;
   }

   public void setRoundDecimals(boolean roundDecimals) {
      this.roundDecimals = roundDecimals;
   }

   public double buyStart() {
      return this.buyStart;
   }

   public void setBuyStart(double buyStart) {
      this.buyStart = buyStart;
   }

   public double buyOffsetPercent() {
      return this.buyOffsetPercent;
   }

   public void setBuyOffsetPercent(double buyOffsetPercent) {
      this.buyOffsetPercent = buyOffsetPercent;
   }

   public double sellStart() {
      return this.sellStart;
   }

   public void setSellStart(double sellStart) {
      this.sellStart = sellStart;
   }

   public double sellOffsetPercent() {
      return this.sellOffsetPercent;
   }

   public void setSellOffsetPercent(double sellOffsetPercent) {
      this.sellOffsetPercent = sellOffsetPercent;
   }

   public double minOffsetPercent() {
      return this.minOffsetPercent;
   }

   public void setMinOffsetPercent(double minOffsetPercent) {
      this.minOffsetPercent = minOffsetPercent;
   }

   public double maxOffsetPercent() {
      return this.maxOffsetPercent;
   }

   public void setMaxOffsetPercent(double maxOffsetPercent) {
      this.maxOffsetPercent = maxOffsetPercent;
   }

   public int stabilizeIntervalSeconds() {
      return this.stabilizeIntervalSeconds;
   }

   public void setStabilizeIntervalSeconds(int stabilizeIntervalSeconds) {
      this.stabilizeIntervalSeconds = Math.max(1, stabilizeIntervalSeconds);
   }

   public double stabilizeAmountPercent() {
      return this.stabilizeAmountPercent;
   }

   public void setStabilizeAmountPercent(double stabilizeAmountPercent) {
      this.stabilizeAmountPercent = stabilizeAmountPercent;
   }

   public double playersStart() {
      return this.playersStart;
   }

   public void setPlayersStart(double playersStart) {
      this.playersStart = playersStart;
   }

   public double playersOffsetPercent() {
      return this.playersOffsetPercent;
   }

   public void setPlayersOffsetPercent(double playersOffsetPercent) {
      this.playersOffsetPercent = playersOffsetPercent;
   }

   public double playersMinOffset() {
      return this.playersMinOffset;
   }

   public void setPlayersMinOffset(double playersMinOffset) {
      this.playersMinOffset = playersMinOffset;
   }

   public double playersMaxOffset() {
      return this.playersMaxOffset;
   }

   public void setPlayersMaxOffset(double playersMaxOffset) {
      this.playersMaxOffset = playersMaxOffset;
   }

   public double currentBuy(ShopRuntimeState.ProductState state) {
      return this.current(true, state);
   }

   public double currentSell(ShopRuntimeState.ProductState state) {
      return this.current(false, state);
   }

   private double current(boolean buySide, ShopRuntimeState.ProductState state) {
      return switch (this.type) {
         case FLAT -> buySide ? this.buy : this.sell;
         case FLOAT -> this.floatValue(buySide, state);
         case DYNAMIC -> this.dynamicValue(buySide, state);
         case PLAYERS -> this.playersValue(buySide);
      };
   }

   private double floatValue(boolean buySide, ShopRuntimeState.ProductState state) {
      double min = buySide ? this.buyMin : this.sellMin;
      double max = buySide ? this.buyMax : this.sellMax;
      if (max < min) {
         double swap = min;
         min = max;
         max = swap;
      }
      double rolled = state == null ? min : (buySide ? state.buyPrice() : state.sellPrice());
      if (rolled < min || rolled > max || rolled < 0.0D) {
         rolled = min == max ? min : ThreadLocalRandom.current().nextDouble(min, max);
         if (state != null) {
            if (buySide) {
               state.setBuyPrice(rolled);
            } else {
               state.setSellPrice(rolled);
            }
         }
      }
      return this.roundDecimals ? Math.round(rolled) : rolled;
   }

   private double dynamicValue(boolean buySide, ShopRuntimeState.ProductState state) {
      double start = buySide ? this.buyStart : this.sellStart;
      double offset = state == null ? 0.0D : (buySide ? state.buyOffset() : state.sellOffset());
      offset = Math.max(this.minOffsetPercent, Math.min(this.maxOffsetPercent, offset));
      return Math.max(0.0D, start * (1.0D + offset / 100.0D));
   }

   private double playersValue(boolean buySide) {
      double start = this.playersStart > 0.0D ? this.playersStart : (buySide ? this.buy : this.sell);
      int online = Math.max(0, Bukkit.getOnlinePlayers().size());
      double offset = this.playersOffsetPercent * online;
      offset = Math.max(this.playersMinOffset, Math.min(this.playersMaxOffset, offset));
      return Math.max(0.0D, start * (1.0D + offset / 100.0D));
   }

   public ProductPricing copy() {
      ProductPricing copy = new ProductPricing();
      copy.type = this.type;
      copy.buy = this.buy;
      copy.sell = this.sell;
      copy.buyMin = this.buyMin;
      copy.buyMax = this.buyMax;
      copy.sellMin = this.sellMin;
      copy.sellMax = this.sellMax;
      copy.floatRefresh = this.floatRefresh;
      copy.floatIntervalSeconds = this.floatIntervalSeconds;
      for (Map.Entry<java.time.DayOfWeek, List<String>> entry : this.floatTimes.entrySet()) {
         copy.floatTimes.put(entry.getKey(), new ArrayList<>(entry.getValue()));
      }
      copy.roundDecimals = this.roundDecimals;
      copy.buyStart = this.buyStart;
      copy.buyOffsetPercent = this.buyOffsetPercent;
      copy.sellStart = this.sellStart;
      copy.sellOffsetPercent = this.sellOffsetPercent;
      copy.minOffsetPercent = this.minOffsetPercent;
      copy.maxOffsetPercent = this.maxOffsetPercent;
      copy.stabilizeIntervalSeconds = this.stabilizeIntervalSeconds;
      copy.stabilizeAmountPercent = this.stabilizeAmountPercent;
      copy.playersStart = this.playersStart;
      copy.playersOffsetPercent = this.playersOffsetPercent;
      copy.playersMinOffset = this.playersMinOffset;
      copy.playersMaxOffset = this.playersMaxOffset;
      return copy;
   }
}
