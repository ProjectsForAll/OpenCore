package gg.drak.opendonut.util;

import java.util.Locale;
import lombok.experimental.UtilityClass;

/**
 * Parses compact durations like {@code 30s}, {@code 5m}, {@code 2h}, {@code 1d12h}, and
 * renders millisecond spans back into the same shape.
 * Units: t=ticks, s=seconds, m=minutes, h=hours, d=days, w=weeks.
 */
@UtilityClass
public class Durations {
    /**
     * @return the duration in milliseconds
     * @throws IllegalArgumentException if the text is not a valid duration
     */
    public static long parseMillis(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Duration is empty.");
        }
        String input = raw.trim().toLowerCase(Locale.ROOT).replace(" ", "");
        long total = 0L;
        StringBuilder number = new StringBuilder();
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            if (Character.isDigit(ch)) {
                number.append(ch);
                continue;
            }
            if (number.isEmpty()) {
                throw new IllegalArgumentException("Duration is missing a number.");
            }
            long amount = Long.parseLong(number.toString());
            total = Math.addExact(total, Math.multiplyExact(amount, unitMillis(ch)));
            number.setLength(0);
        }
        if (!number.isEmpty()) {
            throw new IllegalArgumentException("Duration is missing a unit (s|m|h|d|w).");
        }
        if (total <= 0L) {
            throw new IllegalArgumentException("Duration must be greater than zero.");
        }
        return total;
    }

    /** Like {@link #parseMillis(String)} but returns {@code -1} instead of throwing. */
    public static long tryParseMillis(String raw) {
        try {
            return parseMillis(raw);
        } catch (RuntimeException exception) {
            return -1L;
        }
    }

    private static long unitMillis(char unit) {
        return switch (unit) {
            case 't' -> 50L;
            case 's' -> 1_000L;
            case 'm' -> 60_000L;
            case 'h' -> 3_600_000L;
            case 'd' -> 86_400_000L;
            case 'w' -> 604_800_000L;
            default -> throw new IllegalArgumentException("Unknown duration unit '" + unit + "'.");
        };
    }

    /** {@code 90061000 -> "1d 1h 1m 1s"}; drops zero units, and prints {@code 0s} for nothing. */
    public static String format(long millis) {
        if (millis < 1000L) {
            return "0s";
        }
        long seconds = millis / 1000L;
        long days = seconds / 86_400L;
        long hours = (seconds % 86_400L) / 3_600L;
        long minutes = (seconds % 3_600L) / 60L;
        long secs = seconds % 60L;
        StringBuilder out = new StringBuilder();
        append(out, days, "d");
        append(out, hours, "h");
        append(out, minutes, "m");
        append(out, secs, "s");
        return out.toString();
    }

    /** Like {@link #format(long)} but only the two largest units, for tight spaces. */
    public static String formatShort(long millis) {
        String full = format(millis);
        String[] parts = full.split(" ");
        return parts.length <= 2 ? full : parts[0] + " " + parts[1];
    }

    private static void append(StringBuilder out, long value, String unit) {
        if (value <= 0L) {
            return;
        }
        if (!out.isEmpty()) {
            out.append(' ');
        }
        out.append(value).append(unit);
    }
}
