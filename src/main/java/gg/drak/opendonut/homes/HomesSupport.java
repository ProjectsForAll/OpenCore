package gg.drak.opendonut.homes;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.bukkit.entity.Player;
import skido.KKo0KKoOK;
import skido.oOKoOo0o0K;
import skido.oOo0o0o0KoOK;

final class HomesSupport {
   static final int MAX_NAME_LENGTH = 30;
   static final int MAIN_GUI_HOME_COUNT = 5;
   /** Highest {@code donuthomes.<N>} node scanned when resolving the player's cap. */
   static final int MAX_PERMISSION_HOMES = 100;
   static final String UNLIMITED_PERMISSION = "donuthomes.unlimited";

   private HomesSupport() {
   }

   static oOKoOo0o0K manager() {
      return oOKoOo0o0K.getInstance();
   }

   static boolean hasUnlimited(Player player) {
      return player != null && player.hasPermission(UNLIMITED_PERMISSION);
   }

   /**
    * Effective home cap from {@code donuthomes.<N>} (highest granted N wins).
    * {@link #UNLIMITED_PERMISSION} removes the cap entirely.
    *
    * <p>Implemented here instead of the legacy manager, which only scanned 1–5.
    */
   static int getMaxHomes(Player player) {
      if (player == null) {
         return 0;
      }
      if (hasUnlimited(player)) {
         return Integer.MAX_VALUE;
      }
      for (int amount = MAX_PERMISSION_HOMES; amount >= 1; amount--) {
         if (player.hasPermission("donuthomes." + amount)) {
            return amount;
         }
      }
      return 0;
   }

   static boolean canSetMoreHomes(Player player, List<KKo0KKoOK> homes) {
      int max = getMaxHomes(player);
      if (max <= 0) {
         return false;
      }
      int count = homes == null ? 0 : homes.size();
      return count < max;
   }

   static List<KKo0KKoOK> sortedHomes(List<KKo0KKoOK> homes) {
      if (homes == null || homes.isEmpty()) {
         return List.of();
      }
      return homes.stream()
         .sorted(Comparator.comparingInt(KKo0KKoOK::getNumber))
         .toList();
   }

   /** First {@link #MAIN_GUI_HOME_COUNT} homes in set order (by slot number). */
   static List<KKo0KKoOK> firstMainHomes(List<KKo0KKoOK> homes) {
      List<KKo0KKoOK> sorted = sortedHomes(homes);
      if (sorted.size() <= MAIN_GUI_HOME_COUNT) {
         return sorted;
      }
      return sorted.subList(0, MAIN_GUI_HOME_COUNT);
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

   static String displayName(KKo0KKoOK home) {
      if (home == null) {
         return "";
      }
      String custom = home.getCustomName();
      if (custom != null && !custom.isBlank()) {
         return custom;
      }
      return Integer.toString(home.getNumber());
   }

   static String nameSuffix(KKo0KKoOK home) {
      if (home == null) {
         return "";
      }
      String custom = home.getCustomName();
      if (custom == null || custom.isBlank()) {
         return "";
      }
      return " &7(" + custom + ")";
   }

   static int pickFreeSlot(List<KKo0KKoOK> homes, int maxHomes) {
      if (maxHomes <= 0) {
         return -1;
      }

      Set<Integer> used = new HashSet<>();
      int maxUsed = 0;
      if (homes != null) {
         for (KKo0KKoOK home : homes) {
            used.add(home.getNumber());
            maxUsed = Math.max(maxUsed, home.getNumber());
         }
      }

      if (maxHomes == Integer.MAX_VALUE) {
         for (int slot = 1; slot <= maxUsed + 1; slot++) {
            if (!used.contains(slot)) {
               return slot;
            }
         }
         return maxUsed + 1;
      }

      for (int slot = 1; slot <= maxHomes; slot++) {
         if (!used.contains(slot)) {
            return slot;
         }
      }
      return -1;
   }

   static List<String> tabCompleteHomes(List<KKo0KKoOK> homes, String prefix) {
      if (homes == null || homes.isEmpty()) {
         return List.of();
      }

      String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
      ArrayList<String> suggestions = new ArrayList<>();
      for (KKo0KKoOK home : sortedHomes(homes)) {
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
