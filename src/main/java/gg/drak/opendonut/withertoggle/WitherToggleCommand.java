package gg.drak.opendonut.withertoggle;

import gg.drak.opendonut.util.DurationParser;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

public final class WitherToggleCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.withertoggle";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      WitherToggleService service = WitherToggleService.getInstance();
      if (service == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Wither toggle is not available."));
         return true;
      }

      if (args.length == 0) {
         sender.sendMessage(LegacyColors.color(
            "#FF5555Usage: /withertoggle <on|off|status|temp> [duration]"
         ));
         return true;
      }

      String mode = args[0].toLowerCase(Locale.ROOT);
      switch (mode) {
         case "on" -> {
            service.setEnabled(true);
            sender.sendMessage(LegacyColors.color(
               "#00FC88Wither toggle is now #FFFFFFON#00FC88 — wither spawning is disabled."
            ));
         }
         case "off" -> {
            service.setEnabled(false);
            sender.sendMessage(LegacyColors.color(
               "#00FC88Wither toggle is now #FFFFFFOFF#00FC88 — wither spawning is allowed."
            ));
         }
         case "status" -> sender.sendMessage(LegacyColors.color(
            "#AAAAAAWither toggle: #FFFFFF" + service.describeStatus() + "#AAAAAA."
         ));
         case "temp" -> {
            if (args.length < 2) {
               sender.sendMessage(LegacyColors.color(
                  "#FF5555Usage: /withertoggle temp <amount><t|s|m|h|d>"
               ));
               return true;
            }
            try {
               long ticks = DurationParser.parseToTicks(args[1]);
               service.enableTemporary(ticks);
               sender.sendMessage(LegacyColors.color(
                  "#00FC88Wither toggle is #FFFFFFON#00FC88 for #FFFFFF"
                     + DurationParser.formatTicks(ticks)
                     + "#00FC88 — wither spawning is disabled."
               ));
            } catch (IllegalArgumentException | ArithmeticException exception) {
               sender.sendMessage(LegacyColors.color(
                  "#FF5555Invalid duration. Use e.g. 30t, 10s, 5m, 2h, 1d."
               ));
            }
         }
         default -> sender.sendMessage(LegacyColors.color(
            "#FF5555Usage: /withertoggle <on|off|status|temp> [duration]"
         ));
      }
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         return filter(List.of("on", "off", "status", "temp"), args[0]);
      }
      if (args.length == 2 && args[0].equalsIgnoreCase("temp")) {
         return filter(List.of("30t", "10s", "5m", "1h", "1d"), args[1]);
      }
      return List.of();
   }

   private static List<String> filter(List<String> options, String prefix) {
      String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
      List<String> out = new ArrayList<>();
      for (String option : options) {
         if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
            out.add(option);
         }
      }
      return out;
   }
}
