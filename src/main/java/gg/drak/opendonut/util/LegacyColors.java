package gg.drak.opendonut.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import skido.KoOKKo0K;

public final class LegacyColors {
   private static final Pattern AMPERSAND_HEX_PATTERN = Pattern.compile("&#([A-Fa-f0-9]{6})");
   private static final Pattern LEGACY_HEX_PATTERN = Pattern.compile("[&§]x(?:[&§][0-9A-Fa-f]){6}");

   private LegacyColors() {
   }

   public static String color(String input) {
      if (input == null || input.isEmpty()) {
         return "";
      }
      return KoOKKo0K.color(normalizeHexCodes(input));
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
