package gg.drak.opencore.util;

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

    private static final long DAY = 86_400_000L;
    private static final long MONTH = 30 * DAY;
    private static final long YEAR = 365 * DAY;

    /**
     * Parses a long span such as a rank's time limit, where {@code m} means months: units
     * are min=minutes, h=hours, d=days, w=weeks, m or mo=months (30 days), y=years (365 days).
     * {@code none}, {@code permanent}, {@code 0} or a blank value mean no limit.
     *
     * @return the duration in milliseconds, or {@code 0} for no limit
     * @throws IllegalArgumentException if the text is not a valid duration
     */
    public static long parseLongMillis(String raw) {
        String input = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT).replace(" ", "");
        if (input.isEmpty() || input.equals("none") || input.equals("permanent") || input.equals("0")) {
            return 0L;
        }
        long total = 0L;
        int i = 0;
        while (i < input.length()) {
            int start = i;
            while (i < input.length() && Character.isDigit(input.charAt(i))) {
                i++;
            }
            if (start == i) {
                throw new IllegalArgumentException("Duration is missing a number.");
            }
            long amount = Long.parseLong(input.substring(start, i));
            int unitStart = i;
            while (i < input.length() && Character.isLetter(input.charAt(i))) {
                i++;
            }
            long unit = switch (input.substring(unitStart, i)) {
                case "min" -> 60_000L;
                case "h" -> 3_600_000L;
                case "d" -> DAY;
                case "w" -> 7 * DAY;
                case "m", "mo" -> MONTH;
                case "y" -> YEAR;
                default -> throw new IllegalArgumentException("Unknown duration unit (min|h|d|w|m|y).");
            };
            total = Math.addExact(total, Math.multiplyExact(amount, unit));
        }
        if (total <= 0L) {
            throw new IllegalArgumentException("Duration must be greater than zero.");
        }
        return total;
    }

    /** Like {@link #parseLongMillis(String)} but returns {@code -1} instead of throwing. */
    public static long tryParseLongMillis(String raw) {
        try {
            return parseLongMillis(raw);
        } catch (RuntimeException exception) {
            return -1L;
        }
    }

    /** {@code 1 month + 2 days -> "1mo 2d"}: the reverse of {@link #parseLongMillis(String)}. */
    public static String formatLong(long millis) {
        if (millis < 60_000L) {
            return format(millis);
        }
        StringBuilder out = new StringBuilder();
        long rest = millis;
        append(out, rest / YEAR, "y");
        rest %= YEAR;
        append(out, rest / MONTH, "mo");
        rest %= MONTH;
        append(out, rest / DAY, "d");
        rest %= DAY;
        append(out, rest / 3_600_000L, "h");
        rest %= 3_600_000L;
        append(out, rest / 60_000L, "min");
        return out.toString();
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
