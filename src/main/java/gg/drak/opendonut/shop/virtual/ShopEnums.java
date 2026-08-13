package gg.drak.opendonut.shop.virtual;

import java.util.Locale;

public final class ShopEnums {
   private ShopEnums() {
   }

   public enum ProductType {
      ITEM,
      COMMAND;

      public static ProductType from(String raw) {
         if (raw == null || raw.isBlank()) {
            return ITEM;
         }
         try {
            return valueOf(raw.trim().toUpperCase(Locale.ROOT));
         } catch (IllegalArgumentException ignored) {
            return ITEM;
         }
      }
   }

   public enum PriceType {
      FLAT,
      FLOAT,
      DYNAMIC,
      PLAYERS;

      public static PriceType from(String raw) {
         if (raw == null || raw.isBlank()) {
            return FLAT;
         }
         String key = raw.trim().toUpperCase(Locale.ROOT);
         if ("PLAYER_AMOUNT".equals(key) || "PLAYER".equals(key)) {
            return PLAYERS;
         }
         try {
            return valueOf(key);
         } catch (IllegalArgumentException ignored) {
            return FLAT;
         }
      }

      public PriceType next() {
         return switch (this) {
            case FLAT -> FLOAT;
            case FLOAT -> DYNAMIC;
            case DYNAMIC -> PLAYERS;
            case PLAYERS -> FLAT;
         };
      }
   }

   public enum ShopCurrency {
      MONEY,
      SHARDS;

      public static ShopCurrency from(String raw) {
         if (raw == null || raw.isBlank()) {
            return MONEY;
         }
         String key = raw.trim().toLowerCase(Locale.ROOT);
         if (key.contains("shard")) {
            return SHARDS;
         }
         return MONEY;
      }
   }

   public enum RefreshType {
      INTERVAL,
      FIXED;

      public static RefreshType from(String raw) {
         if (raw != null && raw.trim().equalsIgnoreCase("FIXED")) {
            return FIXED;
         }
         return INTERVAL;
      }
   }
}
