package gg.drak.opendonut.items;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.bukkit.permissions.Permissible;

/**
 * Strips color/style codes from an item rename that the sender is not allowed to use.
 *
 * <p>Permission nodes:
 * <ul>
 *   <li>{@code donutitems.rename.color.<name>} — named colors (e.g. {@code green}, {@code dark_red})</li>
 *   <li>{@code donutitems.rename.color.hex} — {@code #RRGGBB}, {@code &#RRGGBB}, {@code &x&R&R...}</li>
 *   <li>{@code donutitems.rename.style.<name>} — {@code bold}, {@code italic}, {@code underline},
 *       {@code strikethrough}, {@code magic}</li>
 * </ul>
 */
public final class RenameFormatFilter {
   private static final Map<Character, String> COLOR_BY_CODE = Map.ofEntries(
      Map.entry('0', "black"),
      Map.entry('1', "dark_blue"),
      Map.entry('2', "dark_green"),
      Map.entry('3', "dark_aqua"),
      Map.entry('4', "dark_red"),
      Map.entry('5', "dark_purple"),
      Map.entry('6', "gold"),
      Map.entry('7', "gray"),
      Map.entry('8', "dark_gray"),
      Map.entry('9', "blue"),
      Map.entry('a', "green"),
      Map.entry('b', "aqua"),
      Map.entry('c', "red"),
      Map.entry('d', "light_purple"),
      Map.entry('e', "yellow"),
      Map.entry('f', "white")
   );

   private static final Map<Character, String> STYLE_BY_CODE = Map.of(
      'k', "magic",
      'l', "bold",
      'm', "strikethrough",
      'n', "underline",
      'o', "italic"
   );

   private static final Map<String, String> COLOR_ALIASES = Map.of(
      "grey", "gray",
      "dark_grey", "dark_gray",
      "purple", "light_purple",
      "pink", "light_purple"
   );

   private static final Map<String, String> STYLE_ALIASES = Map.of(
      "obfuscated", "magic",
      "obfuscate", "magic",
      "underlined", "underline",
      "strike", "strikethrough",
      "strikethrough", "strikethrough"
   );

   public static final Set<String> COLOR_NAMES = Set.copyOf(COLOR_BY_CODE.values());
   public static final Set<String> STYLE_NAMES = Set.of("bold", "italic", "underline", "strikethrough", "magic");

   private RenameFormatFilter() {
   }

   public static String apply(Permissible permissible, String input) {
      if (input == null || input.isEmpty()) {
         return "";
      }

      StringBuilder output = new StringBuilder(input.length());
      for (int index = 0; index < input.length(); ) {
         char current = input.charAt(index);

         if ((current == '&' || current == '§') && index + 1 < input.length()) {
            int consumed = tryConsumeLegacy(permissible, input, index, output);
            if (consumed > 0) {
               index += consumed;
               continue;
            }
         }

         if (current == '#' && isHexSequence(input, index + 1, 6)) {
            if (hasColor(permissible, "hex")) {
               output.append(input, index, index + 7);
            }
            index += 7;
            continue;
         }

         if (current == '<' && index + 1 < input.length()) {
            int consumed = tryConsumeMiniMessageTag(permissible, input, index, output);
            if (consumed > 0) {
               index += consumed;
               continue;
            }
         }

         output.append(current);
         index++;
      }
      return output.toString();
   }

   private static int tryConsumeLegacy(Permissible permissible, String input, int index, StringBuilder output) {
      char marker = input.charAt(index);
      char code = Character.toLowerCase(input.charAt(index + 1));

      if (code == 'r') {
         output.append(marker).append(input.charAt(index + 1));
         return 2;
      }

      if (code == 'x') {
         int spacedHexLength = spacedHexLength(input, index);
         if (spacedHexLength > 0) {
            if (hasColor(permissible, "hex")) {
               output.append(input, index, index + spacedHexLength);
            }
            return spacedHexLength;
         }
         return 0;
      }

      if (code == '#' && isHexSequence(input, index + 2, 6)) {
         if (hasColor(permissible, "hex")) {
            output.append(input, index, index + 8);
         }
         return 8;
      }

      String color = COLOR_BY_CODE.get(code);
      if (color != null) {
         if (hasColor(permissible, color)) {
            output.append(marker).append(input.charAt(index + 1));
         }
         return 2;
      }

      String style = STYLE_BY_CODE.get(code);
      if (style != null) {
         if (hasStyle(permissible, style)) {
            output.append(marker).append(input.charAt(index + 1));
         }
         return 2;
      }

      return 0;
   }

   private static int tryConsumeMiniMessageTag(Permissible permissible, String input, int index, StringBuilder output) {
      int end = input.indexOf('>', index + 1);
      if (end < 0 || end - index > 32) {
         return 0;
      }

      String raw = input.substring(index + 1, end).trim().toLowerCase(Locale.ROOT);
      if (raw.isEmpty()) {
         return 0;
      }

      boolean closing = raw.startsWith("/");
      String tag = closing ? raw.substring(1) : raw;

      if (tag.equals("reset") || tag.equals("r")) {
         output.append(input, index, end + 1);
         return end - index + 1;
      }

      if (tag.startsWith("#") && isHexSequence(tag, 1, 6) && tag.length() == 7) {
         if (hasColor(permissible, "hex")) {
            output.append(input, index, end + 1);
         }
         return end - index + 1;
      }

      String color = normalizeColorName(tag);
      if (COLOR_NAMES.contains(color)) {
         if (hasColor(permissible, color)) {
            output.append(input, index, end + 1);
         }
         return end - index + 1;
      }

      String style = normalizeStyleName(tag);
      if (STYLE_NAMES.contains(style)) {
         if (hasStyle(permissible, style)) {
            output.append(input, index, end + 1);
         }
         return end - index + 1;
      }

      return 0;
   }

   private static int spacedHexLength(String input, int index) {
      // &x&R&R&G&G&B&B  => 14 chars
      if (index + 13 >= input.length()) {
         return 0;
      }
      for (int offset = 0; offset < 6; offset++) {
         int markerIndex = index + 2 + offset * 2;
         int digitIndex = markerIndex + 1;
         char marker = input.charAt(markerIndex);
         if (marker != '&' && marker != '§') {
            return 0;
         }
         if (Character.digit(input.charAt(digitIndex), 16) < 0) {
            return 0;
         }
      }
      return 14;
   }

   private static boolean isHexSequence(String input, int start, int length) {
      if (start < 0 || start + length > input.length()) {
         return false;
      }
      for (int index = start; index < start + length; index++) {
         if (Character.digit(input.charAt(index), 16) < 0) {
            return false;
         }
      }
      return true;
   }

   public static boolean hasColor(Permissible permissible, String color) {
      return permissible.hasPermission("donutitems.rename.color." + normalizeColorName(color));
   }

   public static boolean hasStyle(Permissible permissible, String style) {
      return permissible.hasPermission("donutitems.rename.style." + normalizeStyleName(style));
   }

   public static String normalizeColorName(String color) {
      String normalized = color.toLowerCase(Locale.ROOT);
      return COLOR_ALIASES.getOrDefault(normalized, normalized);
   }

   public static String normalizeStyleName(String style) {
      String normalized = style.toLowerCase(Locale.ROOT);
      return STYLE_ALIASES.getOrDefault(normalized, normalized);
   }
}
