package gg.drak.opendonut.homes;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.entity.Player;
import skido.KKo0KKoOK;
import skido.oOKoOo0o0K;
import skido.oOo0o0o0KoOK;

final class HomesSupport {
   static final int MAX_NAME_LENGTH = 30;

   private HomesSupport() {
   }

   static oOKoOo0o0K manager() {
      return oOKoOo0o0K.getInstance();
   }

   static CompletableFuture<List<KKo0KKoOK>> getHomes(UUID uuid) {
      return manager().getHomes(uuid);
   }

   static Optional<KKo0KKoOK> findHome(List<KKo0KKoOK> homes, String query) {
      if (homes == null || homes.isEmpty() || query == null || query.isBlank()) {
         return Optional.empty();
      }

      String trimmed = query.trim();
      try {
         int number = Integer.parseInt(trimmed);
         return homes.stream().filter(home -> home.getNumber() == number).findFirst();
      } catch (NumberFormatException ignored) {
      }

      String lower = trimmed.toLowerCase(Locale.ROOT);
      Optional<KKo0KKoOK> exact = homes.stream()
         .filter(home -> {
            String custom = home.getCustomName();
            return custom != null && !custom.isBlank() && custom.equalsIgnoreCase(trimmed);
         })
         .findFirst();
      if (exact.isPresent()) {
         return exact;
      }

      return homes.stream()
         .filter(home -> {
            String custom = home.getCustomName();
            return custom != null && !custom.isBlank() && custom.toLowerCase(Locale.ROOT).startsWith(lower);
         })
         .findFirst();
   }

   static String normalizeName(String raw) {
      if (raw == null) {
         return "";
      }
      return raw.trim();
   }

   static String clampName(String name) {
      if (name.length() <= MAX_NAME_LENGTH) {
         return name;
      }
      return name.substring(0, MAX_NAME_LENGTH);
   }

   static List<String> tabCompleteHomes(List<KKo0KKoOK> homes, String prefix) {
      if (homes == null || homes.isEmpty()) {
         return List.of();
      }

      String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
      ArrayList<String> suggestions = new ArrayList<>();
      for (KKo0KKoOK home : homes.stream().sorted(Comparator.comparingInt(KKo0KKoOK::getNumber)).toList()) {
         String number = Integer.toString(home.getNumber());
         if (number.startsWith(lower)) {
            suggestions.add(number);
         }
         String custom = home.getCustomName();
         if (custom != null && !custom.isBlank() && custom.toLowerCase(Locale.ROOT).startsWith(lower)) {
            suggestions.add(custom);
         }
      }
      return suggestions.stream().distinct().toList();
   }

   static void send(Player player, String key, String fallback) {
      player.sendMessage(message(key, fallback));
   }

   static void send(Player player, String key, String fallback, String placeholder, String value) {
      player.sendMessage(message(key, fallback).replace(placeholder, value));
   }

   static String message(String key, String fallback) {
      try {
         return oOo0o0o0KoOK.get(key, fallback);
      } catch (Throwable ignored) {
         return LegacyColors.color(fallback);
      }
   }

   static void runOnPlayer(Player player, Runnable action) {
      skido.oOKoOoOK.getInstance().runAtEntity(player, () -> {
         if (player.isOnline()) {
            action.run();
         }
      });
   }
}
