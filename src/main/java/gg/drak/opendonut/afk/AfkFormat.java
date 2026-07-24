package gg.drak.opendonut.afk;

/**
 * Formats durations stored in milliseconds into short playtime-style text.
 */
public final class AfkFormat {
   private AfkFormat() {
   }

   public static String formatMillis(long millis) {
      long safe = Math.max(0L, millis);
      long totalSeconds = safe / 1000L;
      long seconds = totalSeconds % 60L;
      long minutes = totalSeconds / 60L % 60L;
      long hours = totalSeconds / 3600L % 24L;
      long days = totalSeconds / 86400L;

      if (days > 0L) {
         return days + "d " + hours + "h";
      }
      if (hours > 0L) {
         return hours + "h " + minutes + "m";
      }
      if (minutes > 0L) {
         return minutes + "m " + seconds + "s";
      }
      return seconds + "s";
   }

   public static long ticksToMillis(long ticks) {
      return Math.max(0L, ticks) * 50L;
   }
}
