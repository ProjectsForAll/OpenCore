package gg.drak.opendonut.staff;

import gg.drak.opendonut.util.LegacyColors;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import skido.KoOKKo0K;
import skido.oOo0o0o0KoOK;

final class StaffSupport {
   private StaffSupport() {
   }

   static boolean requirePlayer(CommandSender sender) {
      if (sender instanceof Player) {
         return true;
      }
      sender.sendMessage(StaffMessages.get("staff.players-only", "#FF5555Only players can use this command."));
      return false;
   }

   static boolean hasPermission(CommandSender sender, String permission) {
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

   static void sendInvalidPlayer(CommandSender sender) {
      sender.sendMessage(StaffMessages.invalidPlayer());
   }

   static void teleport(Player player, Location location) {
      skido.oOKoOoOK.getInstance().teleportAsync(player, location);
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

   static String replace(String message, String placeholder, String value) {
      return message.replace(placeholder, value);
   }
}
