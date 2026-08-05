package gg.drak.opendonut.staff;

import gg.drak.opendonut.util.LegacyColors;
import java.util.Collections;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

public final class BroadcastCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.staff.broadcast";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, PERMISSION)) {
         return true;
      }

      if (args.length < 1) {
         sender.sendMessage(StaffMessages.get(
            "staff.broadcast-usage",
            "#FF5555Usage: /broadcast <message>"
         ));
         return true;
      }

      String message = String.join(" ", args).trim();
      if (message.isEmpty()) {
         sender.sendMessage(StaffMessages.get(
            "staff.broadcast-usage",
            "#FF5555Usage: /broadcast <message>"
         ));
         return true;
      }

      String line = LegacyColors.color(
         StaffSupport.replace(
            StaffMessages.get(
               "staff.broadcast-format",
               "#FF5555&l[Broadcast] #FFFFFF%message%"
            ),
            "%message%",
            message
         )
      );

      Bukkit.broadcastMessage(line);
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      return Collections.emptyList();
   }
}
