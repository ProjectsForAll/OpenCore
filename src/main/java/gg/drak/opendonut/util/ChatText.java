package gg.drak.opendonut.util;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

/**
 * Colour, price, and action-bar helpers.
 *
 * <p>Replaces {@code skido.KoOKKo0K} for OpenDonut code. The obfuscated original still ships
 * inside the runtime jar and is still called by its own classes, so the behaviour here is a
 * deliberate match rather than a clean-slate design — prices cross between jar code and
 * OpenDonut code through configs and the database, so the two formatters must agree.
 *
 * <p>Behaviour verified against the jar copy, including its quirks:
 * <ul>
 *   <li>{@code 999999} formats as {@code $1000K}, not {@code $1M} — the suffix is chosen from
 *       the raw value but the mantissa is rounded afterwards, so it can reach 1000.</li>
 *   <li>Negative values are never abbreviated: {@code -1500} formats as {@code $-1500}.</li>
 *   <li>Abbreviating is lossy: {@code 1234.567} formats as {@code $1.23K}, which parses
 *       back as {@code 1230}.</li>
 * </ul>
 */
public final class ChatText {
   private static final Pattern HEX_PATTERN = Pattern.compile("#([A-Fa-f0-9]{6})");
   private static final char COLOR_CHAR = '§';
   private static final int MAX_CACHE_SIZE = 1000;

   /** Returned by {@link #parseFormattedPrice(String)} when the text is not a number. */
   public static final double INVALID_PRICE = -1.0D;

   /** Bounded LRU so repeated formatting of the same strings stays cheap. */
   private static final Map<String, String> COLOR_CACHE = new LinkedHashMap<>(16, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
         return size() > MAX_CACHE_SIZE;
      }
   };

   private ChatText() {
   }

   /** Translates {@code #RRGGBB} and {@code &} codes, caching the result. */
   public static String color(String input) {
      if (input == null || input.isEmpty()) {
         return input;
      }
      synchronized (COLOR_CACHE) {
         String cached = COLOR_CACHE.get(input);
         if (cached != null) {
            return cached;
         }
      }
      String result = colorUncached(input);
      synchronized (COLOR_CACHE) {
         COLOR_CACHE.put(input, result);
      }
      return result;
   }

   /** {@link #color(String)} without the cache, for one-off strings. */
   public static String colorUncached(String input) {
      if (input == null || input.isEmpty()) {
         return input;
      }
      return ChatColor.translateAlternateColorCodes('&', translateHexCodes(input));
   }

   /** Rewrites every {@code #RRGGBB} occurrence into the legacy {@code §x§R§R…} form. */
   private static String translateHexCodes(String input) {
      Matcher matcher = HEX_PATTERN.matcher(input);
      StringBuilder builder = new StringBuilder(input.length());
      while (matcher.find()) {
         matcher.appendReplacement(builder, Matcher.quoteReplacement(toLegacyHex(matcher.group(1))));
      }
      return matcher.appendTail(builder).toString();
   }

   /**
    * Converts a single {@code #RRGGBB} value to the legacy {@code §x§R§R§G§G§B§B} sequence.
    *
    * <p>Matches the jar copy: only the colour sequence is returned, any trailing text in the
    * argument is dropped.
    */
   public static String translateHex(String hex) {
      if (hex == null) {
         return null;
      }
      Matcher matcher = HEX_PATTERN.matcher(hex);
      return matcher.find() ? toLegacyHex(matcher.group(1)) : hex;
   }

   private static String toLegacyHex(String digits) {
      StringBuilder builder = new StringBuilder(14).append(COLOR_CHAR).append('x');
      for (char digit : digits.toCharArray()) {
         builder.append(COLOR_CHAR).append(digit);
      }
      return builder.toString();
   }

   public static void clearCache() {
      synchronized (COLOR_CACHE) {
         COLOR_CACHE.clear();
      }
   }

   /** Removes colour codes from an already-coloured string. */
   public static String strip(String input) {
      return input == null ? null : ChatColor.stripColor(input);
   }

   /**
    * Formats a currency amount, abbreviating at each power of a thousand.
    *
    * <p>Negative amounts are returned unabbreviated, matching the jar copy.
    */
   public static String formatPrice(double amount) {
      return "$" + formatNumber(amount);
   }

   private static String formatNumber(double amount) {
      double absolute = Math.abs(amount);
      if (amount < 0.0D || absolute < 1000.0D) {
         return trimTrailingZeros(amount);
      }
      if (absolute < 1_000_000.0D) {
         return trimTrailingZeros(round(amount / 1_000.0D)) + "K";
      }
      if (absolute < 1_000_000_000.0D) {
         return trimTrailingZeros(round(amount / 1_000_000.0D)) + "M";
      }
      if (absolute < 1_000_000_000_000.0D) {
         return trimTrailingZeros(round(amount / 1_000_000_000.0D)) + "B";
      }
      if (absolute < 1.0E15D) {
         return trimTrailingZeros(round(amount / 1_000_000_000_000.0D)) + "T";
      }
      if (absolute < 1.0E18D) {
         return trimTrailingZeros(round(amount / 1.0E15D)) + "q";
      }
      return trimTrailingZeros(round(amount / 1.0E18D)) + "Q";
   }

   private static double round(double value) {
      return Math.round(value * 100.0D) / 100.0D;
   }

   /** Renders without a trailing {@code .0}, so whole amounts read as integers. */
   private static String trimTrailingZeros(double value) {
      if (value == Math.floor(value) && !Double.isInfinite(value)) {
         return String.valueOf((long) value);
      }
      String text = String.valueOf(value);
      return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
   }

   /**
    * Parses a formatted price back to a number, accepting {@code $}, thousands separators,
    * and a {@code K}/{@code M}/{@code B}/{@code T} suffix in either case.
    *
    * <p>Returns the jar copy's {@code -1} sentinel for unparseable input, which callers use to
    * detect a bad amount — a plain {@code 0} would read as a free item.
    *
    * @return the parsed amount, or {@code -1} when the text is not a number
    */
   public static double parseFormattedPrice(String input) {
      if (input == null || input.isBlank()) {
         return INVALID_PRICE;
      }
      String text = input.trim().replace("$", "").replace(",", "").replace("_", "");
      if (text.isEmpty()) {
         return INVALID_PRICE;
      }
      char suffix = text.charAt(text.length() - 1);
      double multiplier = switch (suffix) {
         case 'k', 'K' -> 1_000.0D;
         case 'm', 'M' -> 1_000_000.0D;
         case 'b', 'B' -> 1_000_000_000.0D;
         case 't', 'T' -> 1_000_000_000_000.0D;
         // The jar copy parses both cases as 1e15 even though it formats 1e18 as "Q";
         // matched deliberately so values round-trip between the two implementations.
         case 'q', 'Q' -> 1.0E15D;
         default -> 1.0D;
      };
      if (multiplier != 1.0D) {
         text = text.substring(0, text.length() - 1);
      }
      try {
         return Double.parseDouble(text.trim()) * multiplier;
      } catch (NumberFormatException exception) {
         return INVALID_PRICE;
      }
   }

   /** Sends a coloured action-bar message. */
   public static void sendActionBar(Player player, String message) {
      if (player != null && message != null) {
         player.spigot().sendMessage(
            net.md_5.bungee.api.ChatMessageType.ACTION_BAR,
            net.md_5.bungee.api.chat.TextComponent.fromLegacyText(color(message))
         );
      }
   }

   /** Sends the same message to both the action bar and chat. */
   public static void sendActionBarAndChat(Player player, String message) {
      if (player != null && message != null) {
         sendActionBar(player, message);
         player.sendMessage(color(message));
      }
   }
}
