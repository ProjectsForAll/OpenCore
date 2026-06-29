package gg.drak.opendonut.util;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class PlayerTabCompletion {
   private PlayerTabCompletion() {
   }

   public static List<String> onlineNames(String prefix) {
      String lowerPrefix = normalizePrefix(prefix);
      return Bukkit.getOnlinePlayers().stream()
         .map(Player::getName)
         .filter(name -> name != null && name.toLowerCase(Locale.ROOT).startsWith(lowerPrefix))
         .sorted(Comparator.comparing(name -> name.toLowerCase(Locale.ROOT)))
         .toList();
   }

   public static List<String> onlineNamesExcludingSender(CommandSender sender, String prefix) {
      String lowerPrefix = normalizePrefix(prefix);
      String senderName = sender instanceof Player player ? player.getName() : null;
      return Bukkit.getOnlinePlayers().stream()
         .map(Player::getName)
         .filter(name -> name != null && (senderName == null || !name.equalsIgnoreCase(senderName)))
         .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(lowerPrefix))
         .sorted(Comparator.comparing(name -> name.toLowerCase(Locale.ROOT)))
         .toList();
   }

   public static List<String> onlineNamesIncludingSender(CommandSender sender, String prefix) {
      return onlineNames(prefix);
   }

   private static String normalizePrefix(String prefix) {
      return prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
   }
}
