package gg.drak.opendonut.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import lombok.experimental.UtilityClass;

/**
 * Compact number formatting ({@code 1.5K}, {@code 2M}) and the matching parser, so any
 * amount a player sees can be typed back into a command.
 */
@UtilityClass
public class Numbers {
    private static final String[] SUFFIXES = {"", "K", "M", "B", "T", "Q"};

    /** {@code 1500 -> "1.5K"}, {@code 999 -> "999"}, {@code 1234567 -> "1.23M"}. */
    public static String compact(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return "0";
        }
        boolean negative = value < 0;
        double abs = Math.abs(value);
        int tier = 0;
        while (abs >= 1000.0D && tier < SUFFIXES.length - 1) {
            abs /= 1000.0D;
            tier++;
        }
        // Truncating (not rounding) keeps 999,999 at "999.99K" instead of "1000K", and never
        // shows a player more than they actually have.
        BigDecimal rounded = BigDecimal.valueOf(abs).setScale(2, RoundingMode.DOWN);
        String number = rounded.stripTrailingZeros().toPlainString();
        return (negative ? "-" : "") + number + SUFFIXES[tier];
    }

    public static String money(double value) {
        return "$" + compact(value);
    }

    /** Whole numbers with thousands separators, for counters such as kills or blocks. */
    public static String grouped(long value) {
        return String.format(Locale.ROOT, "%,d", value);
    }

    /**
     * Parses {@code 1500}, {@code 1.5k}, {@code $2M}, {@code 1,000} and similar.
     *
     * @return the amount, or {@code NaN} when the text is not a number
     */
    public static double parse(String input) {
        if (input == null) {
            return Double.NaN;
        }
        String text = input.trim().replace("$", "").replace(",", "").replace("_", "");
        if (text.isEmpty()) {
            return Double.NaN;
        }
        double multiplier = 1.0D;
        char last = Character.toUpperCase(text.charAt(text.length() - 1));
        for (int i = 1; i < SUFFIXES.length; i++) {
            if (SUFFIXES[i].charAt(0) == last) {
                multiplier = Math.pow(1000.0D, i);
                text = text.substring(0, text.length() - 1).trim();
                break;
            }
        }
        try {
            double value = Double.parseDouble(text) * multiplier;
            return Double.isFinite(value) ? value : Double.NaN;
        } catch (NumberFormatException exception) {
            return Double.NaN;
        }
    }

    /** Parses a strictly positive amount, or returns {@code NaN}. */
    public static double parsePositive(String input) {
        double value = parse(input);
        return value > 0.0D ? value : Double.NaN;
    }

    public static int parseInt(String input, int fallback) {
        try {
            return Integer.parseInt(input.trim());
        } catch (RuntimeException exception) {
            return fallback;
        }
    }
}
