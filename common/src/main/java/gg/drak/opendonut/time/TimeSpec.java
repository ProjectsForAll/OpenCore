package gg.drak.opendonut.time;

import java.util.Locale;
import java.util.Map;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * Reads the time arguments of {@code /time}. Minecraft's day is 24000 ticks starting at
 * 6:00 AM, so one in-game hour is 1000 ticks and noon is tick 6000.
 */
@UtilityClass
public class TimeSpec {
    public static final long DAY = 24_000L;

    /** Named times of day, as ticks into the day. */
    public static final Map<String, Long> NAMED = Map.of(
            "dawn", 23_000L,     // 5:00 AM, sunrise begins
            "morning", 0L,       // 6:00 AM
            "day", 1_000L,       // 7:00 AM, vanilla's /time set day
            "noon", 6_000L,      // 12:00 PM
            "sundown", 12_000L,  // 6:00 PM, sunset begins
            "dusk", 13_000L,     // 7:00 PM, vanilla's /time set night
            "night", 13_000L,
            "midnight", 18_000L  // 12:00 AM
    );

    private static final Pattern CLOCK_12 = Pattern.compile("(\\d{1,2})(?::(\\d{2}))?(?::(\\d{2}))?(am|pm)", Pattern.CASE_INSENSITIVE);
    private static final Pattern CLOCK_24 = Pattern.compile("(\\d{1,2}):(\\d{2})(?::(\\d{2}))?");
    // Unit letters are case-sensitive: lower case are real time, upper case in-game time.
    private static final Pattern AMOUNT = Pattern.compile("(\\d+(?:\\.\\d+)?)([tdshmSHM])");

    /**
     * An amount of time in ticks: {@code t} ticks, {@code d} in-game days, {@code s}/{@code m}/{@code h}
     * real seconds, minutes and hours, {@code S}/{@code M}/{@code H} in-game seconds, minutes and hours.
     */
    public static OptionalLong amount(String raw) {
        Matcher matcher = AMOUNT.matcher(raw == null ? "" : raw.trim());
        if (!matcher.matches()) {
            return OptionalLong.empty();
        }
        double value = Double.parseDouble(matcher.group(1));
        double perUnit = switch (matcher.group(2)) {
            case "t" -> 1;
            case "d" -> DAY;
            case "s" -> 20;
            case "m" -> 20 * 60;
            case "h" -> 20 * 60 * 60;
            case "S" -> 1_000.0 / 3_600.0;
            case "M" -> 1_000.0 / 60.0;
            case "H" -> 1_000;
            default -> 0;
        };
        double ticks = value * perUnit;
        return ticks > Long.MAX_VALUE / 4 ? OptionalLong.empty() : OptionalLong.of(Math.round(ticks));
    }

    /**
     * A time to set, in ticks: a named time, a clock time ({@code 3PM}, {@code 3:30pm},
     * {@code 15:30}), or an {@link #amount(String) amount} counted from tick 0.
     */
    public static OptionalLong target(String raw) {
        if (raw == null) {
            return OptionalLong.empty();
        }
        String text = raw.trim();
        Long named = NAMED.get(text.toLowerCase(Locale.ROOT));
        if (named != null) {
            return OptionalLong.of(named);
        }
        Matcher twelve = CLOCK_12.matcher(text);
        if (twelve.matches()) {
            int hour = Integer.parseInt(twelve.group(1));
            if (hour < 1 || hour > 12) {
                return OptionalLong.empty();
            }
            boolean pm = twelve.group(4).equalsIgnoreCase("pm");
            return clock(hour % 12 + (pm ? 12 : 0), twelve.group(2), twelve.group(3));
        }
        Matcher twentyFour = CLOCK_24.matcher(text);
        if (twentyFour.matches()) {
            int hour = Integer.parseInt(twentyFour.group(1));
            return hour > 24 ? OptionalLong.empty() : clock(hour % 24, twentyFour.group(2), twentyFour.group(3));
        }
        return amount(text);
    }

    private static OptionalLong clock(int hour24, String minutes, String seconds) {
        int minute = minutes == null ? 0 : Integer.parseInt(minutes);
        int second = seconds == null ? 0 : Integer.parseInt(seconds);
        if (minute > 59 || second > 59) {
            return OptionalLong.empty();
        }
        double ticks = Math.floorMod(hour24 - 6, 24) * 1_000.0 + minute * 1_000.0 / 60.0 + second * 1_000.0 / 3_600.0;
        return OptionalLong.of(Math.round(ticks) % DAY);
    }

    /** The first full time at or after {@code now} whose time of day matches {@code ticks}. */
    public static long next(long now, long ticks) {
        long target = now - Math.floorMod(now, DAY) + Math.floorMod(ticks, DAY);
        return target < now ? target + DAY : target;
    }

    /** A time of day split into a 24-hour clock. */
    public record Clock(int hour24, int minute, int second) {
        public static Clock of(long fullTime) {
            long dayTicks = Math.floorMod(fullTime, DAY);
            // 3.6 real seconds of in-game clock pass per tick; tick 0 is 06:00:00.
            long secondsOfDay = (dayTicks * 3_600L / 1_000L + 6 * 3_600L) % (24 * 3_600L);
            return new Clock((int) (secondsOfDay / 3_600), (int) (secondsOfDay / 60 % 60), (int) (secondsOfDay % 60));
        }

        public int hour12() {
            return hour24 % 12 == 0 ? 12 : hour24 % 12;
        }

        public boolean am() {
            return hour24 < 12;
        }
    }
}
