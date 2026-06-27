package gg.drak.opendonut.staff;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import skido.oOo0o0o0KoOK;

public final class StaffSupport {
   private StaffSupport() {
   }

   public static boolean requirePlayer(CommandSender sender) {
      if (sender instanceof Player) {
         return true;
      }
      sender.sendMessage(StaffMessages.get("staff.players-only", "#FF5555Only players can use this command."));
      return false;
   }

   public static boolean hasPermission(CommandSender sender, String permission) {
      if (sender.hasPermission(permission)) {
         return true;
      }
      sender.sendMessage(StaffMessages.noPermission());
      return false;
   }

   static Optional<Player> findOnlinePlayer(String name) {
      Player player = Bukkit.getPlayer(name);
      if (player == null || !player.isOnline()) {
         return Optional.empty();
      }
      return Optional.of(player);
   }

   public static Optional<StaffTarget> resolvePlayer(String name) {
      if (name == null || name.isBlank()) {
         return Optional.empty();
      }

      Player online = Bukkit.getPlayer(name);
      if (online != null && online.isOnline()) {
         return Optional.of(new StaffTarget(online, online));
      }

      OfflinePlayer offline = Bukkit.getOfflinePlayer(name);
      if (!offline.hasPlayedBefore() && !offline.isOnline()) {
         return Optional.empty();
      }
      return Optional.of(new StaffTarget(offline, offline.isOnline() ? offline.getPlayer() : null));
   }

   public static Optional<StaffTarget> resolveTarget(CommandSender sender, String name, boolean othersPermission) {
      if (name == null || name.isBlank()) {
         return Optional.empty();
      }
      if (sender instanceof Player player && player.getName().equalsIgnoreCase(name)) {
         return Optional.of(new StaffTarget(player, player));
      }
      if (!othersPermission) {
         sender.sendMessage(StaffMessages.noPermission());
         return Optional.empty();
      }
      return resolvePlayer(name);
   }

   public static void sendInvalidPlayer(CommandSender sender) {
      sender.sendMessage(StaffMessages.invalidPlayer());
   }

   public static void sendOfflineApplied(CommandSender sender, String playerName) {
      sender.sendMessage(StaffSupport.replace(
         StaffMessages.get("staff.offline-applied", "#AAAAAAChanges for offline player #38C1FC%player%#AAAAAA will apply when they join."),
         "%player%",
         playerName
      ));
   }

   public static void teleport(Player player, Location location) {
      skido.oOKoOoOK.getInstance().teleportAsync(player, location);
   }

   public static void applyFlightState(Player player, boolean enabled) {
      player.setAllowFlight(enabled);
      player.setFlying(enabled);
      if (!enabled && player.getGameMode() == GameMode.SURVIVAL) {
         player.setFlying(false);
      }
   }

   public static List<String> tabCompletePlayerNames(CommandSender sender, String prefix) {
      String lowerPrefix = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
      ArrayList<String> names = new ArrayList<>();
      for (Player online : Bukkit.getOnlinePlayers()) {
         String name = online.getName();
         if (name != null && name.toLowerCase(Locale.ROOT).startsWith(lowerPrefix)) {
            names.add(name);
         }
      }
      for (OfflinePlayer offline : Bukkit.getOfflinePlayers()) {
         String name = offline.getName();
         if (name == null || !offline.hasPlayedBefore()) {
            continue;
         }
         if (name.toLowerCase(Locale.ROOT).startsWith(lowerPrefix) && !names.contains(name)) {
            names.add(name);
         }
      }
      if (sender instanceof Player player) {
         String self = player.getName();
         if (self != null && self.toLowerCase(Locale.ROOT).startsWith(lowerPrefix) && !names.contains(self)) {
            names.add(self);
         }
      }
      Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
      return names;
   }

   static String color(String message) {
      return LegacyColors.color(message);
   }

   static String getMessage(String key, String fallback) {
      try {
         return oOo0o0o0KoOK.get(key, fallback);
      } catch (Throwable ignored) {
         return LegacyColors.color(fallback);
      }
   }

   public static String replace(String message, String placeholder, String value) {
      return message.replace(placeholder, value);
   }
}
