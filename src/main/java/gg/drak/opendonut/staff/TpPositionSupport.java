package gg.drak.opendonut.staff;

import gg.drak.opendonut.staff.offline.StaffOfflineService;
import java.util.Collections;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * Shared coordinate teleport logic for /tppos and /tp &lt;x&gt; &lt;y&gt; &lt;z&gt;.
 */
public final class TpPositionSupport {
   private TpPositionSupport() {
   }

   public static boolean looksLikePositionArgs(String[] args) {
      if (args.length < 1) {
         return false;
      }
      if (isCoordToken(args[0])) {
         return true;
      }
      return looksLikePlayerTarget(args);
   }

   public static boolean teleport(CommandSender sender, String[] args) {
      if (args.length < 1) {
         sendUsage(sender);
         return true;
      }

      Player defaultTarget = sender instanceof Player player ? player : null;
      ResolvedTarget resolved = resolveTarget(sender, args, defaultTarget);
      if (resolved == null) {
         return true;
      }

      StaffTarget target = resolved.target();
      String[] coordArgs = resolved.coordArgs();
      Location base = resolved.baseLocation();
      World world = base.getWorld();
      if (world == null) {
         sender.sendMessage(StaffMessages.get("staff.tppos-invalid", "#FF5555Invalid coordinates."));
         return true;
      }

      ParsedPosition position = parsePosition(coordArgs, base);
      if (position == null) {
         sender.sendMessage(StaffMessages.get("staff.tppos-invalid", "#FF5555Invalid coordinates."));
         return true;
      }

      Location location = new Location(world, position.x(), position.y(), position.z(), position.yaw(), position.pitch());
      StaffOfflineService offlineService = StaffOfflineService.getInstance();
      if (offlineService == null) {
         sender.sendMessage(StaffMessages.get("staff.unavailable", "#FF5555Staff services are unavailable."));
         return true;
      }

      offlineService.teleportOffline(target, location);

      String coords = formatCoord(position.x()) + ", " + formatCoord(position.y()) + ", " + formatCoord(position.z());
      boolean self = sender instanceof Player player && player.getUniqueId().equals(target.uuid());
      if (self) {
         sender.sendMessage(StaffSupport.replace(
            StaffMessages.get("staff.tppos-self", "#00FC88Teleported to #38C1FC%coords%#00FC88."),
            "%coords%",
            coords
         ));
      } else {
         sender.sendMessage(StaffSupport.replace(
            StaffSupport.replace(
               StaffMessages.get("staff.tppos-other", "#00FC88Teleported #38C1FC%player%#00FC88 to #38C1FC%coords%#00FC88."),
               "%player%",
               target.name()
            ),
            "%coords%",
            coords
         ));
         if (target.isOnline()) {
            target.player().ifPresent(player -> player.sendMessage(StaffSupport.replace(
               StaffMessages.get("staff.tppos-target", "#AAAAAAA staff member teleported you to #38C1FC%coords%#AAAAAA."),
               "%coords%",
               coords
            )));
         } else {
            StaffSupport.sendOfflineApplied(sender, target.name());
         }
      }

      return true;
   }

   public static List<String> tabComplete(CommandSender sender, String[] args) {
      if (args.length == 1 && !isCoordToken(args[0])) {
         return StaffSupport.tabCompletePlayerNames(sender, args[0]);
      }
      return Collections.emptyList();
   }

   private static ResolvedTarget resolveTarget(CommandSender sender, String[] args, Player defaultTarget) {
      if (looksLikePlayerTarget(args)) {
         if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.others")) {
            return null;
         }
         StaffTarget target = StaffSupport.resolvePlayer(args[0]).orElse(null);
         if (target == null) {
            StaffSupport.sendInvalidPlayer(sender);
            return null;
         }
         Location base = StaffOfflineService.getInstance() == null
            ? target.player().map(Player::getLocation).orElse(null)
            : StaffOfflineService.getInstance().resolveLocation(target).orElse(null);
         if (base == null) {
            sender.sendMessage(StaffMessages.get("staff.offline-location-unavailable", "#FF5555Could not resolve that player's location."));
            return null;
         }
         return new ResolvedTarget(target, slice(args, 1), base);
      }

      if (defaultTarget == null) {
         sender.sendMessage(StaffMessages.get("staff.players-only", "#FF5555Only players can use this command."));
         return null;
      }
      return new ResolvedTarget(new StaffTarget(defaultTarget, defaultTarget), args, defaultTarget.getLocation());
   }

   private static boolean looksLikePlayerTarget(String[] args) {
      if (args.length < 2 || isCoordToken(args[0])) {
         return false;
      }
      if (StaffSupport.resolvePlayer(args[0]).isEmpty()) {
         return false;
      }
      if (args.length == 2) {
         return isCoordToken(args[1]) || isAngleToken(args[1]);
      }
      if (args.length == 3) {
         return isCoordToken(args[1]) || isAngleToken(args[1]);
      }
      if (args.length == 4) {
         return isCoordToken(args[1]) && isCoordToken(args[2]) && isCoordToken(args[3]);
      }
      if (args.length == 5) {
         return isCoordToken(args[1]) && isCoordToken(args[2]) && isCoordToken(args[3])
            && isAngleToken(args[4]);
      }
      return args.length == 6
         && isCoordToken(args[1]) && isCoordToken(args[2]) && isCoordToken(args[3]);
   }

   static ParsedPosition parsePosition(String[] args, Location base) {
      return switch (args.length) {
         case 2 -> parseTwoArgs(args, base);
         case 3 -> parseThreeArgs(args, base);
         case 4 -> parseFourArgs(args, base);
         case 5 -> parseFiveArgs(args, base);
         default -> null;
      };
   }

   private static ParsedPosition parseTwoArgs(String[] args, Location base) {
      if (args[0].startsWith("~") || args[1].startsWith("~")) {
         Double x = parseCoord(args[0], base.getX());
         Double y = parseCoord(args[1], base.getY());
         if (x == null || y == null) {
            return null;
         }
         return new ParsedPosition(x, y, base.getZ(), base.getYaw(), base.getPitch());
      }

      Float yaw = parseAngle(args[0], base.getYaw());
      Float pitch = parseAngle(args[1], base.getPitch());
      if (yaw == null || pitch == null) {
         return null;
      }
      return new ParsedPosition(base.getX(), base.getY(), base.getZ(), yaw, pitch);
   }

   private static ParsedPosition parseThreeArgs(String[] args, Location base) {
      if (isCoordToken(args[0]) && isCoordToken(args[1]) && isCoordToken(args[2])) {
         return positionFromCoords(args[0], args[1], args[2], base, base.getYaw(), base.getPitch());
      }
      return null;
   }

   private static ParsedPosition parseFourArgs(String[] args, Location base) {
      ParsedPosition position = positionFromCoords(args[0], args[1], args[2], base, base.getYaw(), base.getPitch());
      if (position == null) {
         return null;
      }
      Float yaw = parseAngle(args[3], base.getYaw());
      return yaw == null
         ? null
         : new ParsedPosition(position.x(), position.y(), position.z(), yaw, base.getPitch());
   }

   private static ParsedPosition parseFiveArgs(String[] args, Location base) {
      ParsedPosition position = positionFromCoords(args[0], args[1], args[2], base, base.getYaw(), base.getPitch());
      if (position == null) {
         return null;
      }
      Float yaw = parseAngle(args[3], base.getYaw());
      Float pitch = parseAngle(args[4], base.getPitch());
      if (yaw == null || pitch == null) {
         return null;
      }
      return new ParsedPosition(position.x(), position.y(), position.z(), yaw, pitch);
   }

   private static ParsedPosition positionFromCoords(
      String xToken,
      String yToken,
      String zToken,
      Location base,
      float yaw,
      float pitch
   ) {
      Double x = parseCoord(xToken, base.getX());
      Double y = parseCoord(yToken, base.getY());
      Double z = parseCoord(zToken, base.getZ());
      if (x == null || y == null || z == null) {
         return null;
      }
      return new ParsedPosition(
         centerOnBlock(xToken, x),
         y,
         centerOnBlock(zToken, z),
         yaw,
         pitch
      );
   }

   private static double centerOnBlock(String token, double value) {
      if (token.equals("~") || token.startsWith("~")) {
         return value;
      }
      if (!token.contains(".")) {
         return value + 0.5D;
      }
      return value;
   }

   static boolean isCoordToken(String value) {
      if (value == null) {
         return false;
      }
      if (value.startsWith("~")) {
         if (value.length() == 1) {
            return true;
         }
         try {
            return Double.isFinite(Double.parseDouble(value.substring(1)));
         } catch (NumberFormatException ex) {
            return false;
         }
      }
      return parseCoord(value, 0.0D) != null;
   }

   private static boolean isAngleToken(String value) {
      if ("~".equals(value)) {
         return true;
      }
      return parseAngle(value, 0.0F) != null;
   }

   private static Double parseCoord(String value, double relativeTo) {
      try {
         if (value == null) {
            return null;
         }
         double parsed;
         if (value.startsWith("~")) {
            if (value.length() == 1) {
               return relativeTo;
            }
            parsed = relativeTo + Double.parseDouble(value.substring(1));
         } else {
            parsed = Double.parseDouble(value);
         }
         return Double.isFinite(parsed) ? parsed : null;
      } catch (NumberFormatException ex) {
         return null;
      }
   }

   private static Float parseAngle(String value, float relativeTo) {
      if (value == null) {
         return null;
      }
      if ("~".equals(value)) {
         return relativeTo;
      }
      try {
         float parsed = Float.parseFloat(value);
         return Float.isFinite(parsed) ? parsed : null;
      } catch (NumberFormatException ex) {
         return null;
      }
   }

   private static String formatCoord(double value) {
      if (value == (long) value) {
         return Long.toString((long) value);
      }
      return Double.toString(value);
   }

   private static String[] slice(String[] args, int from) {
      String[] result = new String[args.length - from];
      System.arraycopy(args, from, result, 0, result.length);
      return result;
   }

   private static void sendUsage(CommandSender sender) {
      sender.sendMessage(StaffMessages.get(
         "staff.tppos-usage",
         "#FF5555Usage: /tppos <x> <y> <z> [yaw] [pitch] or /tppos <player> <x> <y> <z> [yaw] [pitch]"
      ));
   }

   private record ResolvedTarget(StaffTarget target, String[] coordArgs, Location baseLocation) {
   }

   record ParsedPosition(double x, double y, double z, float yaw, float pitch) {
   }
}
