package gg.drak.opendonut.staff;

import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import skido.oOo0o0oOo0K;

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

      Player destination = StaffSupport.findOnlinePlayer(args[0]).orElse(null);
      if (destination == null) {
         StaffSupport.sendInvalidPlayer(sender);
         return true;
      }

      if (args.length == 1) {
         if (!StaffSupport.requirePlayer(sender)) {
            return true;
         }
         Player mover = (Player) sender;
         StaffSupport.teleport(mover, destination.getLocation());
         sender.sendMessage(StaffSupport.replace(
            StaffMessages.get("staff.tp-self", "#00FC88Teleported to #38C1FC%player%#00FC88."),
            "%player%",
            destination.getName()
         ));
         return true;
      }

      if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.others")) {
         return true;
      }

      Player mover = StaffSupport.findOnlinePlayer(args[1]).orElse(null);
      if (mover == null) {
         StaffSupport.sendInvalidPlayer(sender);
         return true;
      }

      StaffSupport.teleport(mover, destination.getLocation());
      if (sender.equals(mover)) {
         sender.sendMessage(StaffSupport.replace(
            StaffMessages.get("staff.tp-self", "#00FC88Teleported to #38C1FC%player%#00FC88."),
            "%player%",
            destination.getName()
         ));
      } else {
         sender.sendMessage(StaffSupport.replace(
            StaffSupport.replace(
               StaffMessages.get("staff.tp-other", "#00FC88Teleported #38C1FC%player%#00FC88 to #38C1FC%target%#00FC88."),
               "%player%",
               mover.getName()
            ),
            "%target%",
            destination.getName()
         ));
         mover.sendMessage(StaffSupport.replace(
            StaffMessages.get("staff.tp-target", "#AAAAAAA staff member teleported you to #38C1FC%target%#AAAAAA."),
            "%target%",
            destination.getName()
         ));
      }

      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length >= 1 && TpPositionSupport.looksLikePositionArgs(args)) {
         return TpPositionSupport.tabComplete(sender, args);
      }
      if (args.length == 1 || (args.length == 2 && sender.hasPermission("donutsmpcore.staff.others"))) {
         return oOo0o0oOo0K.allOnlineNamesIncludingSender(sender, args[args.length - 1]);
      }
      return Collections.emptyList();
   }
}
