package gg.drak.opendonut.staff;

import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import skido.oOo0o0oOo0K;

public final class FlyspeedCommand implements CommandExecutor, TabCompleter {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.flyspeed")) {
         return true;
      }

      if (args.length < 1) {
         sender.sendMessage(StaffMessages.get("staff.flyspeed-usage", "#FF5555Usage: /flyspeed <1-10> [player]"));
         return true;
      }

      float speed;
      try {
         int value = Integer.parseInt(args[0]);
         if (value < 1 || value > 10) {
            sender.sendMessage(StaffMessages.get("staff.flyspeed-range", "#FF5555Fly speed must be between 1 and 10."));
            return true;
         }
         speed = value / 10.0F;
      } catch (NumberFormatException ex) {
         sender.sendMessage(StaffMessages.get("staff.flyspeed-range", "#FF5555Fly speed must be between 1 and 10."));
         return true;
      }

      Player target;
      if (args.length >= 2) {
         if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.others")) {
            return true;
         }
         target = StaffSupport.findOnlinePlayer(args[1]).orElse(null);
         if (target == null) {
            StaffSupport.sendInvalidPlayer(sender);
            return true;
         }
      } else if (sender instanceof Player player) {
         target = player;
      } else {
         sender.sendMessage(StaffMessages.get("staff.flyspeed-usage", "#FF5555Usage: /flyspeed <1-10> [player]"));
         return true;
      }

      target.setFlySpeed(speed);
      String speedLabel = args[0];

      if (sender.equals(target)) {
         sender.sendMessage(StaffSupport.replace(
            StaffMessages.get("staff.flyspeed-self", "#00FC88Fly speed set to #38C1FC%speed%#00FC88."),
            "%speed%",
            speedLabel
         ));
      } else {
         sender.sendMessage(StaffSupport.replace(
            StaffSupport.replace(
               StaffMessages.get("staff.flyspeed-other", "#00FC88Set #38C1FC%player%#00FC88's fly speed to #38C1FC%speed%#00FC88."),
               "%player%",
               target.getName()
            ),
            "%speed%",
            speedLabel
         ));
         target.sendMessage(StaffSupport.replace(
            StaffMessages.get("staff.flyspeed-target", "#00FC88Your fly speed was set to #38C1FC%speed%#00FC88."),
            "%speed%",
            speedLabel
         ));
      }

      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         return List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10");
      }
      if (args.length == 2 && sender.hasPermission("donutsmpcore.staff.others")) {
         return oOo0o0oOo0K.allOnlineNamesIncludingSender(sender, args[1]);
      }
      return Collections.emptyList();
   }
}
