package gg.drak.opendonut.cmi;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class CmiHomesParser {
   private CmiHomesParser() {
   }

   static List<CmiHome> parseHomes(String raw) {
      if (raw == null || raw.isBlank()) {
         return List.of();
      }

      String trimmed = raw.trim();
      if (trimmed.startsWith("{")) {
         return parseJsonHomes(trimmed);
      }
      return parseLegacyHomes(trimmed);
   }

   private static List<CmiHome> parseJsonHomes(String json) {
      ArrayList<CmiHome> homes = new ArrayList<>();
      int index = 0;
      while ((index = json.indexOf('"', index)) >= 0) {
         int nameStart = index + 1;
         int nameEnd = json.indexOf('"', nameStart);
         if (nameEnd < 0) {
            break;
         }

         String name = json.substring(nameStart, nameEnd);
         int arrayStart = json.indexOf('[', nameEnd);
         if (arrayStart < 0) {
            break;
         }
         int arrayEnd = json.indexOf(']', arrayStart);
         if (arrayEnd < 0) {
            break;
         }

         List<String> values = splitJsonStrings(json.substring(arrayStart + 1, arrayEnd));
         if (!values.isEmpty()) {
            String location = values.get(0);
            boolean bedHome = isBedMarker(name)
               || (values.size() > 1 && "b".equalsIgnoreCase(values.get(1)));
            parseLocation(name, location, bedHome).ifPresent(homes::add);
         }

         index = arrayEnd + 1;
      }

      return List.copyOf(homes);
   }

   private static List<String> splitJsonStrings(String arrayContent) {
      ArrayList<String> values = new ArrayList<>();
      int index = 0;
      while (index < arrayContent.length()) {
         int quote = arrayContent.indexOf('"', index);
         if (quote < 0) {
            break;
         }

         StringBuilder builder = new StringBuilder();
         int cursor = quote + 1;
         while (cursor < arrayContent.length()) {
            char character = arrayContent.charAt(cursor);
            if (character == '\\' && cursor + 1 < arrayContent.length()) {
               builder.append(arrayContent.charAt(cursor + 1));
               cursor += 2;
               continue;
            }
            if (character == '"') {
               values.add(builder.toString());
               index = cursor + 1;
               break;
            }
            builder.append(character);
            cursor++;
         }

         if (cursor >= arrayContent.length()) {
            break;
         }
      }

      return values;
   }

   private static List<CmiHome> parseLegacyHomes(String raw) {
      ArrayList<CmiHome> homes = new ArrayList<>();
      for (String entry : raw.split(";")) {
         if (entry.isBlank()) {
            continue;
         }

         int separator = entry.indexOf("%%");
         if (separator <= 0 || separator >= entry.length() - 2) {
            continue;
         }

         String name = entry.substring(0, separator);
         parseLocation(name, entry.substring(separator + 2), isBedMarker(name)).ifPresent(homes::add);
      }

      return List.copyOf(homes);
   }

   private static boolean isBedMarker(String name) {
      return "bed".equalsIgnoreCase(name) || "b".equalsIgnoreCase(name);
   }

   private static Optional<CmiHome> parseLocation(String name, String locationPart, boolean bedHome) {
      int firstColon = locationPart.indexOf(':');
      if (firstColon <= 0 || firstColon >= locationPart.length() - 1) {
         return Optional.empty();
      }

      String worldName = locationPart.substring(0, firstColon);
      String[] coordinates = locationPart.substring(firstColon + 1).split(":");
      if (coordinates.length < 3) {
         return Optional.empty();
      }

      try {
         double x = Double.parseDouble(coordinates[0]);
         double y = Double.parseDouble(coordinates[1]);
         double z = Double.parseDouble(coordinates[2]);
         float pitch = coordinates.length > 3 ? Float.parseFloat(coordinates[3]) : 0.0F;
         float yaw = coordinates.length > 4 ? Float.parseFloat(coordinates[4]) : 0.0F;
         return Optional.of(new CmiHome(name, worldName, x, y, z, pitch, yaw, bedHome));
      } catch (NumberFormatException ignored) {
         return Optional.empty();
      }
   }
}
