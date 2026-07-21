package gg.drak.opendonut.playtime;

/**
 * Formats Minecraft playtime ticks ({@code Statistic.PLAY_ONE_MINUTE}) into readable text.
 */
public final class PlaytimeFormat {
   private PlaytimeFormat() {
   }

   public static String format(long ticks) {
      long safe = Math.max(0L, ticks);
      long totalSeconds = safe / 20L;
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

   public static String formatDetailed(long ticks) {
      long safe = Math.max(0L, ticks);
      long totalSeconds = safe / 20L;
      long seconds = totalSeconds % 60L;
      long minutes = totalSeconds / 60L % 60L;
      long hours = totalSeconds / 3600L % 24L;
      long days = totalSeconds / 86400L;
      return days + "d " + hours + "h " + minutes + "m " + seconds + "s";
   }

   public static long days(long ticks) {
      return Math.max(0L, ticks) / 20L / 86400L;
   }

   public static long hoursPart(long ticks) {
      return Math.max(0L, ticks) / 20L / 3600L % 24L;
   }

   public static long minutesPart(long ticks) {
      return Math.max(0L, ticks) / 20L / 60L % 60L;
   }

   public static long secondsPart(long ticks) {
      return Math.max(0L, ticks) / 20L % 60L;
   }
}
