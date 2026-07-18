package gg.drak.opendonut.collections;

import java.text.NumberFormat;
import java.util.Locale;

public final class CollectionsFormat {
   private static final NumberFormat NUMBER_FORMAT = NumberFormat.getIntegerInstance(Locale.US);
   private static final String[] ROMAN = {
      "", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"
   };

   private CollectionsFormat() {
   }

   public static String formatAmount(long amount) {
      return NUMBER_FORMAT.format(amount);
   }

   public static String toRoman(int tier) {
      if (tier <= 0) {
         return "0";
      }
      if (tier < ROMAN.length) {
         return ROMAN[tier];
      }
      return String.valueOf(tier);
   }

   public static String formatPercent(int maxed, int total) {
      if (total <= 0) {
         return "0";
      }
      return String.valueOf(Math.round(maxed * 100.0 / total));
   }
}
