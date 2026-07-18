package gg.drak.opendonut.karma;

import gg.drak.opendonut.staff.StaffSupport;
import gg.drak.opendonut.staff.StaffTarget;
import gg.drak.opendonut.util.LegacyColors;
import gg.drak.opendonut.util.PlayerTabCompletion;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class WbCommand implements CommandExecutor, TabCompleter {
   public static final String ADMIN_PERMISSION = "donutsmpcore.karma.admin";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      KarmaService service = KarmaService.getInstance();
      if (service == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Karma is not available."));
         return true;
      }

      if (args.length == 0) {
         if (!(sender instanceof Player player)) {
            sender.sendMessage(LegacyColors.color("#FF5555Only players can open the /wb GUI."));
            return true;
         }
         new KarmaToggleGui(player, KarmaToggleGui.Mode.WELCOME_BACK).open();
         return true;
      }

      String mode = args[0].toLowerCase(Locale.ROOT);
      if (!mode.equals("on") && !mode.equals("off")) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /wb [on|off] [player]"));
         return true;
      }
      boolean enabled = mode.equals("on");

      if (args.length == 1) {
         if (!(sender instanceof Player player)) {
            sender.sendMessage(LegacyColors.color("#FF5555Usage: /wb <on|off> <player>"));
            return true;
         }
         if (!service.setAutoWb(player.getUniqueId(), player.getName(), enabled)) {
            player.sendMessage(LegacyColors.color("#FF5555Failed to update auto welcome back."));
            return true;
         }
         player.sendMessage(LegacyColors.color("#00FC88Auto welcome back is now " + (enabled ? "ON" : "OFF") + "."));
         return true;
      }

      if (!sender.hasPermission(ADMIN_PERMISSION)) {
         sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to toggle this for others."));
         return true;
      }

      StaffTarget target = StaffSupport.resolvePlayer(args[1]).orElse(null);
      if (target == null) {
         StaffSupport.sendInvalidPlayer(sender);
         return true;
      }
      if (!service.setAutoWb(target.offline().getUniqueId(), target.name(), enabled)) {
         sender.sendMessage(LegacyColors.color("#FF5555Failed to update auto welcome back."));
         return true;
      }
      sender.sendMessage(LegacyColors.color(
         "#00FC88Set auto welcome back for &f" + target.name() + " #00FC88to " + (enabled ? "ON" : "OFF") + "."
      ));
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         return filter(List.of("on", "off"), args[0]);
      }
      if (args.length == 2 && sender.hasPermission(ADMIN_PERMISSION)) {
         return PlayerTabCompletion.onlineNames(args[1]);
      }
      return List.of();
   }

   private static List<String> filter(List<String> options, String prefix) {
      String lower = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
      List<String> out = new ArrayList<>();
      for (String option : options) {
         if (option.startsWith(lower)) {
            out.add(option);
         }
      }
      return out;
   }
}
