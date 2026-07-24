package gg.drak.opendonut.util;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Parses compact durations like {@code 30t}, {@code 10s}, {@code 5m}, {@code 2h}, {@code 1d}.
 * Units: t=ticks, s=seconds, m=minutes, h=hours, d=days.
 */
public final class DurationParser {
   private DurationParser() {
   }

   /**
    * @return duration in Minecraft ticks
    * @throws IllegalArgumentException if the input is invalid
    */
   public static long parseToTicks(String raw) {
      if (raw == null || raw.isBlank()) {
         throw new IllegalArgumentException("Duration is empty.");
      }

      String input = raw.trim().toLowerCase(Locale.ROOT);
      long totalTicks = 0L;
      StringBuilder number = new StringBuilder();

      for (int i = 0; i < input.length(); i++) {
         char ch = input.charAt(i);
         if (Character.isDigit(ch)) {
            number.append(ch);
            continue;
         }
         if (number.length() == 0) {
            throw new IllegalArgumentException("Duration is missing a number.");
         }

         long amount = Long.parseLong(number.toString());
         totalTicks = Math.addExact(totalTicks, unitToTicks(amount, ch));
         number.setLength(0);
      }

      if (number.length() > 0) {
         throw new IllegalArgumentException("Duration is missing a unit (t|s|m|h|d).");
      }
      if (totalTicks <= 0L) {
         throw new IllegalArgumentException("Duration must be greater than zero.");
      }
      return totalTicks;
   }

   public static long ticksToMillis(long ticks) {
      return ticks * 50L;
   }

   public static String formatTicks(long ticks) {
      if (ticks <= 0L) {
         return "0s";
      }

      long millis = ticksToMillis(ticks);
      long days = TimeUnit.MILLISECONDS.toDays(millis);
      millis -= TimeUnit.DAYS.toMillis(days);
      long hours = TimeUnit.MILLISECONDS.toHours(millis);
      millis -= TimeUnit.HOURS.toMillis(hours);
      long minutes = TimeUnit.MILLISECONDS.toMinutes(millis);
      millis -= TimeUnit.MINUTES.toMillis(minutes);
      long seconds = TimeUnit.MILLISECONDS.toSeconds(millis);
      long remTicks = ticks % 20L;

      StringBuilder out = new StringBuilder();
      if (days > 0L) {
         out.append(days).append('d');
      }
      if (hours > 0L) {
         if (out.length() > 0) {
            out.append(' ');
         }
         out.append(hours).append('h');
      }
      if (minutes > 0L) {
         if (out.length() > 0) {
            out.append(' ');
         }
         out.append(minutes).append('m');
      }
      if (seconds > 0L || out.length() == 0) {
         if (out.length() > 0) {
            out.append(' ');
         }
         out.append(seconds).append('s');
      }
      if (days == 0L && hours == 0L && minutes == 0L && seconds == 0L && remTicks > 0L) {
         return remTicks + "t";
      }
      return out.toString();
   }

   private static long unitToTicks(long amount, char unit) {
      return switch (unit) {
         case 't' -> amount;
         case 's' -> Math.multiplyExact(amount, 20L);
         case 'm' -> Math.multiplyExact(amount, 20L * 60L);
         case 'h' -> Math.multiplyExact(amount, 20L * 60L * 60L);
         case 'd' -> Math.multiplyExact(amount, 20L * 60L * 60L * 24L);
         default -> throw new IllegalArgumentException("Unknown duration unit '" + unit + "'.");
      };
   }
}
