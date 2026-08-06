package gg.drak.opendonut.staff;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class NearCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.staff.near";
   public static final double DEFAULT_RADIUS = 300.0D;
   public static final double MAX_RADIUS = 10_000.0D;

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, PERMISSION)) {
         return true;
      }
      if (!StaffSupport.requirePlayer(sender)) {
         return true;
      }

      Player player = (Player) sender;
      double radius = DEFAULT_RADIUS;
      if (args.length >= 1) {
         try {
            radius = Double.parseDouble(args[0]);
         } catch (NumberFormatException exception) {
            player.sendMessage(LegacyColors.color("#FF5555Invalid distance: #FFFFFF" + args[0]));
            return true;
         }
         if (radius <= 0.0D) {
            player.sendMessage(LegacyColors.color("#FF5555Distance must be greater than 0."));
            return true;
         }
         if (radius > MAX_RADIUS) {
            radius = MAX_RADIUS;
         }
      }

      Location origin = player.getLocation();
      World world = origin.getWorld();
      if (world == null) {
         player.sendMessage(LegacyColors.color("#FF5555Could not resolve your world."));
         return true;
      }

      double radiusSq = radius * radius;
      ArrayList<NearbyPlayer> nearby = new ArrayList<>();
      for (Player other : world.getPlayers()) {
         if (other.getUniqueId().equals(player.getUniqueId())) {
            continue;
         }
         if (!player.canSee(other)) {
            continue;
         }
         Location otherLoc = other.getLocation();
         if (otherLoc.getWorld() == null || !otherLoc.getWorld().equals(world)) {
            continue;
         }
         double distanceSq = origin.distanceSquared(otherLoc);
         if (distanceSq <= radiusSq) {
            nearby.add(new NearbyPlayer(other.getName(), Math.sqrt(distanceSq)));
         }
      }

      nearby.sort(Comparator.comparingDouble(NearbyPlayer::distance));

      int shownRadius = (int) Math.round(radius);
      if (nearby.isEmpty()) {
         player.sendMessage(LegacyColors.color(
            "#AAAAAANo players within #FFFFFF" + shownRadius + " #AAAAAAblocks."
         ));
         return true;
      }

      player.sendMessage(LegacyColors.color(
         "#38C1FCPlayers within #FFFFFF" + shownRadius + " #38C1FCblocks (#FFFFFF"
            + nearby.size()
            + "#38C1FC):"
      ));
      for (NearbyPlayer entry : nearby) {
         player.sendMessage(LegacyColors.color(
            "#AAAAAA- #FFFFFF" + entry.name() + " #AAAAAA(#00FC88"
               + formatDistance(entry.distance())
               + "m#AAAAAA)"
         ));
      }
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1 && sender.hasPermission(PERMISSION)) {
         String prefix = args[0].toLowerCase(Locale.ROOT);
         List<String> suggestions = List.of("50", "100", "200", "300", "500", "1000");
         ArrayList<String> matches = new ArrayList<>();
         for (String suggestion : suggestions) {
            if (suggestion.startsWith(prefix)) {
               matches.add(suggestion);
            }
         }
         return matches;
      }
      return Collections.emptyList();
   }

   private static String formatDistance(double distance) {
      if (distance < 10.0D) {
         return String.format(Locale.ROOT, "%.1f", distance);
      }
      return String.valueOf(Math.round(distance));
   }

   private record NearbyPlayer(String name, double distance) {
   }
}
