package gg.drak.opendonut.staff;

import gg.drak.opendonut.staff.offline.StaffOfflineService;
import java.util.Collections;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class TpCommand implements CommandExecutor, TabCompleter {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.tp")) {
         return true;
      }
      if (args.length < 1) {
         sender.sendMessage(StaffMessages.get(
            "staff.tp-usage",
            "#FF5555Usage: /tp <target> [player] or /tp <x> <y> <z> [yaw] [pitch]"
         ));
         return true;
      }

      if (TpPositionSupport.looksLikePositionArgs(args)) {
         if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.tppos")) {
            return true;
         }
         return TpPositionSupport.teleport(sender, args);
      }

      StaffTarget destination = StaffSupport.resolvePlayer(args[0]).orElse(null);
      if (destination == null) {
         StaffSupport.sendInvalidPlayer(sender);
         return true;
      }

      StaffOfflineService offlineService = StaffOfflineService.getInstance();
      if (offlineService == null) {
         sender.sendMessage(StaffMessages.get("staff.unavailable", "#FF5555Staff services are unavailable."));
         return true;
      }

      Location destinationLocation = offlineService.resolveLocation(destination).orElse(null);
      if (destinationLocation == null || destinationLocation.getWorld() == null) {
         sender.sendMessage(StaffMessages.get("staff.offline-location-unavailable", "#FF5555Could not resolve that player's location."));
         return true;
      }

      if (args.length == 1) {
         if (!StaffSupport.requirePlayer(sender)) {
            return true;
         }
         Player mover = (Player) sender;
         StaffSupport.teleport(mover, destinationLocation);
         sender.sendMessage(StaffSupport.replace(
            StaffMessages.get("staff.tp-self", "#00FC88Teleported to #38C1FC%player%#00FC88."),
            "%player%",
            destination.name()
         ));
         return true;
      }

      if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.others")) {
         return true;
      }

      StaffTarget mover = StaffSupport.resolvePlayer(args[1]).orElse(null);
      if (mover == null) {
         StaffSupport.sendInvalidPlayer(sender);
         return true;
      }

      offlineService.teleportOffline(mover, destinationLocation);
      if (sender instanceof Player player && player.getUniqueId().equals(mover.uuid())) {
         sender.sendMessage(StaffSupport.replace(
            StaffMessages.get("staff.tp-self", "#00FC88Teleported to #38C1FC%player%#00FC88."),
            "%player%",
            destination.name()
         ));
      } else {
         sender.sendMessage(StaffSupport.replace(
            StaffSupport.replace(
               StaffMessages.get("staff.tp-other", "#00FC88Teleported #38C1FC%player%#00FC88 to #38C1FC%target%#00FC88."),
               "%player%",
               mover.name()
            ),
            "%target%",
            destination.name()
         ));
         if (mover.isOnline()) {
            mover.player().ifPresent(player -> player.sendMessage(StaffSupport.replace(
               StaffMessages.get("staff.tp-target", "#AAAAAAA staff member teleported you to #38C1FC%target%#AAAAAA."),
               "%target%",
               destination.name()
            )));
         } else {
            StaffSupport.sendOfflineApplied(sender, mover.name());
         }
      }

      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length >= 1 && TpPositionSupport.looksLikePositionArgs(args)) {
         return TpPositionSupport.tabComplete(sender, args);
      }
      if (args.length == 1 || (args.length == 2 && sender.hasPermission("donutsmpcore.staff.others"))) {
         return StaffSupport.tabCompletePlayerNames(sender, args[args.length - 1]);
      }
      return Collections.emptyList();
   }
}
