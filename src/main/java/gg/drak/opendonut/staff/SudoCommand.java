package gg.drak.opendonut.staff;

import gg.drak.opendonut.util.PlayerTabCompletion;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class SudoCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.staff.sudo";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, PERMISSION)) {
         return true;
      }

      if (args.length < 2) {
         sender.sendMessage(StaffMessages.get(
            "staff.sudo-usage",
            "#FF5555Usage: /sudo <player> <command...> #AAAAAAor #FFFFFF/sudo <player> c:<message>"
         ));
         return true;
      }

      Player target = Bukkit.getPlayerExact(args[0]);
      if (target == null || !target.isOnline()) {
         // Fall back to partial match used elsewhere if exact name fails.
         target = StaffSupport.findOnlinePlayer(args[0]).orElse(null);
      }
      if (target == null) {
         StaffSupport.sendInvalidPlayer(sender);
         return true;
      }

      String joined = String.join(" ", Arrays.copyOfRange(args, 1, args.length)).trim();
      if (joined.isEmpty()) {
         sender.sendMessage(StaffMessages.get(
            "staff.sudo-usage",
            "#FF5555Usage: /sudo <player> <command...> #AAAAAAor #FFFFFF/sudo <player> c:<message>"
         ));
         return true;
      }

      if (joined.regionMatches(true, 0, "c:", 0, 2)) {
         String message = joined.substring(2).trim();
         if (message.isEmpty()) {
            sender.sendMessage(StaffMessages.get(
               "staff.sudo-empty-chat",
               "#FF5555Provide a chat message after c:"
            ));
            return true;
         }
         target.chat(message);
         sender.sendMessage(StaffSupport.replace(
            StaffSupport.replace(
               StaffMessages.get(
                  "staff.sudo-chat",
                  "#00FC88Forced #38C1FC%player% #00FC88to chat: #FFFFFF%message%"
               ),
               "%player%",
               target.getName()
            ),
            "%message%",
            message
         ));
         return true;
      }

      String commandLine = joined.startsWith("/") ? joined.substring(1) : joined;
      if (commandLine.isBlank()) {
         sender.sendMessage(StaffMessages.get(
            "staff.sudo-empty-command",
            "#FF5555Provide a command for the player to run."
         ));
         return true;
      }

      target.performCommand(commandLine);
      sender.sendMessage(StaffSupport.replace(
         StaffSupport.replace(
            StaffMessages.get(
               "staff.sudo-command",
               "#00FC88Forced #38C1FC%player% #00FC88to run: #FFFFFF/%command%"
            ),
            "%player%",
            target.getName()
         ),
         "%command%",
         commandLine
      ));
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.hasPermission(PERMISSION)) {
         return Collections.emptyList();
      }
      if (args.length == 1) {
         return PlayerTabCompletion.onlineNames(args[0]);
      }
      if (args.length == 2) {
         String prefix = args[1].toLowerCase(Locale.ROOT);
         return Bukkit.getCommandMap().getKnownCommands().keySet().stream()
            .filter(name -> name != null && !name.contains(":"))
            .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix.startsWith("/") ? prefix.substring(1) : prefix))
            .sorted()
            .limit(50)
            .map(name -> prefix.startsWith("/") ? "/" + name : name)
            .collect(Collectors.toList());
      }
      return Collections.emptyList();
   }
}
