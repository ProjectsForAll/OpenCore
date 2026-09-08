package gg.drak.opendonut.util;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import gg.drak.opendonut.util.ChatText;

public final class LegacyColors {
   private static final Pattern AMPERSAND_HEX_PATTERN = Pattern.compile("&#([A-Fa-f0-9]{6})");
   private static final Pattern LEGACY_HEX_PATTERN = Pattern.compile("[&§]x(?:[&§][0-9A-Fa-f]){6}");
   private static final Pattern MINIMESSAGE_COLOR_TAG = Pattern.compile(
      "<(#[0-9a-fA-F]{6}|black|dark_blue|dark_green|dark_aqua|dark_red|dark_purple|gold|gray|grey|dark_gray|dark_grey|blue|green|aqua|red|light_purple|yellow|white)>"
   );
   private static final Pattern MINIMESSAGE_FEATURE_PATTERN = Pattern.compile("<(gradient|rainbow)[ :>]");

   private static final LegacyComponentSerializer AMPERSAND_SERIALIZER = LegacyComponentSerializer.builder()
      .character('&')
      .hexColors()
      .build();
   private static final LegacyComponentSerializer SECTION_SERIALIZER = LegacyComponentSerializer.builder()
      .character('§')
      .hexColors()
      .useUnusualXRepeatedCharacterHexFormat()
      .build();
   private static final MiniMessage MINI_MESSAGE = MiniMessage.miniMessage();

   private static final Map<Character, String> COLOR_CODES = Map.ofEntries(
      Map.entry('0', "<black>"),
      Map.entry('1', "<dark_blue>"),
      Map.entry('2', "<dark_green>"),
      Map.entry('3', "<dark_aqua>"),
      Map.entry('4', "<dark_red>"),
      Map.entry('5', "<dark_purple>"),
      Map.entry('6', "<gold>"),
      Map.entry('7', "<gray>"),
      Map.entry('8', "<dark_gray>"),
      Map.entry('9', "<blue>"),
      Map.entry('a', "<green>"),
      Map.entry('b', "<aqua>"),
      Map.entry('c', "<red>"),
      Map.entry('d', "<light_purple>"),
      Map.entry('e', "<yellow>"),
      Map.entry('f', "<white>")
   );

   private static final Map<Character, String> FORMAT_CODES = Map.of(
      'k', "<obfuscated>",
      'l', "<bold>",
      'm', "<strikethrough>",
      'n', "<underlined>",
      'o', "<italic>"
   );

   private LegacyColors() {
   }

   public static String color(String input) {
      if (input == null || input.isEmpty()) {
         return "";
      }
      return ChatText.color(normalizeHexCodes(input));
   }

   /**
    * Parses legacy/MiniMessage text into section-sign legacy format with vanilla formatting rules.
    */
   public static String toLegacySection(String input) {
      if (input == null || input.isEmpty()) {
         return "";
      }

      if (requiresMiniMessage(input)) {
         try {
            String miniMessage = applyMiniMessageColorResets(convertLegacyToMiniMessage(convertLegacyHexToMiniMessage(input)));
            Component component = MINI_MESSAGE.deserialize(miniMessage);
            return SECTION_SERIALIZER.serialize(component);
         } catch (Exception ignored) {
            return color(input);
         }
      }

      try {
         Component component = AMPERSAND_SERIALIZER.deserialize(input);
         return SECTION_SERIALIZER.serialize(component);
      } catch (Exception ignored) {
         return color(input);
      }
   }

   public static String normalizeHexCodes(String input) {
      if (input == null || input.isEmpty()) {
         return input;
      }

      String normalized = replaceAmpersandHexWithHash(input);
      return replaceLegacySpacedHexWithHash(normalized);
   }

   public static String convertLegacyHexToMiniMessage(String input) {
      if (input == null || input.isEmpty()) {
         return input;
      }

      String converted = replaceAmpersandHexWithMiniMessageTag(input);
      return replaceLegacySpacedHexWithMiniMessageTag(converted);
   }

   public static String convertLegacyToMiniMessage(String input) {
      if (input == null || input.isEmpty()) {
         return "";
      }

      String prepared = convertLegacyHexToMiniMessage(input);
      StringBuilder output = new StringBuilder(prepared.length() + 64);
      boolean colorActive = false;

      for (int index = 0; index < prepared.length(); index++) {
         char current = prepared.charAt(index);

         if (current == '<' && prepared.regionMatches(index, "<#", 0, 2)) {
            int end = prepared.indexOf('>', index);
            if (end > index && isHexSequence(prepared, index + 2, end - index - 2)) {
               if (colorActive) {
                  output.append("<reset>");
               }
               output.append(prepared, index, end + 1);
               colorActive = true;
               index = end;
               continue;
            }
         }

         if ((current == '&' || current == '§') && index + 1 < prepared.length()) {
            char code = Character.toLowerCase(prepared.charAt(index + 1));
            String colorTag = COLOR_CODES.get(code);
            if (colorTag != null) {
               if (colorActive) {
                  output.append("<reset>");
               }
               output.append(colorTag);
               colorActive = true;
               index++;
               continue;
            }

            if (code == 'r') {
               output.append("<reset>");
               colorActive = false;
               index++;
               continue;
            }

            String formatTag = FORMAT_CODES.get(code);
            if (formatTag != null) {
               output.append(formatTag);
               index++;
               continue;
            }
         }

         output.append(current);
      }

      return output.toString();
   }

   public static String applyMiniMessageColorResets(String input) {
      if (input == null || input.isEmpty() || input.indexOf('<') < 0) {
         return input;
      }

      Matcher matcher = MINIMESSAGE_COLOR_TAG.matcher(input);
      if (!matcher.find()) {
         return input;
      }

      matcher.reset();
      StringBuffer buffer = new StringBuffer(input.length() + 32);
      boolean firstColor = true;

      while (matcher.find()) {
         String replacement = firstColor ? matcher.group() : "<reset>" + matcher.group();
         firstColor = false;
         matcher.appendReplacement(buffer, Matcher.quoteReplacement(replacement));
      }

      matcher.appendTail(buffer);
      return buffer.toString();
   }

   private static boolean requiresMiniMessage(String input) {
      if (MINIMESSAGE_FEATURE_PATTERN.matcher(input).find()) {
         return true;
      }
      return input.indexOf('<') >= 0
         && (input.contains("<#") || MINIMESSAGE_COLOR_TAG.matcher(input).find());
   }

   private static String replaceAmpersandHexWithHash(String input) {
      if (input.indexOf('&') < 0 || input.indexOf('#') < 0) {
         return input;
      }

      Matcher matcher = AMPERSAND_HEX_PATTERN.matcher(input);
      StringBuffer buffer = new StringBuffer(input.length());
      while (matcher.find()) {
         matcher.appendReplacement(buffer, Matcher.quoteReplacement("#" + matcher.group(1)));
      }
      matcher.appendTail(buffer);
      return buffer.toString();
   }

   private static String replaceLegacySpacedHexWithHash(String input) {
      if (input.indexOf('x') < 0 && input.indexOf('X') < 0) {
         return input;
      }

      Matcher matcher = LEGACY_HEX_PATTERN.matcher(input);
      if (!matcher.find()) {
         return input;
      }

      matcher.reset();
      StringBuffer buffer = new StringBuffer(input.length());
      while (matcher.find()) {
         matcher.appendReplacement(buffer, Matcher.quoteReplacement(extractHash(matcher.group())));
      }
      matcher.appendTail(buffer);
      return buffer.toString();
   }

   private static String replaceAmpersandHexWithMiniMessageTag(String input) {
      if (input.indexOf('&') < 0 || input.indexOf('#') < 0) {
         return input;
      }

      Matcher matcher = AMPERSAND_HEX_PATTERN.matcher(input);
      StringBuffer buffer = new StringBuffer(input.length());
      while (matcher.find()) {
         matcher.appendReplacement(buffer, Matcher.quoteReplacement("<#" + matcher.group(1) + ">"));
      }
      matcher.appendTail(buffer);
      return buffer.toString();
   }

   private static String replaceLegacySpacedHexWithMiniMessageTag(String input) {
      if (input.indexOf('x') < 0 && input.indexOf('X') < 0) {
         return input;
      }

      Matcher matcher = LEGACY_HEX_PATTERN.matcher(input);
      if (!matcher.find()) {
         return input;
      }

      matcher.reset();
      StringBuffer buffer = new StringBuffer(input.length());
      while (matcher.find()) {
         matcher.appendReplacement(buffer, Matcher.quoteReplacement(extractHexTag(matcher.group())));
      }
      matcher.appendTail(buffer);
      return buffer.toString();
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

   private static String extractHash(String matched) {
      StringBuilder hex = new StringBuilder("#");
      for (int index = 3; index < matched.length(); index += 2) {
         hex.append(matched.charAt(index));
      }
      return hex.toString();
   }

   private static String extractHexTag(String matched) {
      return "<" + extractHash(matched) + ">";
   }
}
