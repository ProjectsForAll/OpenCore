package gg.drak.opendonut.staff;

import java.util.Collections;
import java.util.List;
import org.bukkit.GameMode;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import skido.oOo0o0oOo0K;

public final class FlyCommand implements CommandExecutor, TabCompleter {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.fly")) {
         return true;
      }

      Player target;
      if (args.length >= 1) {
         if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.others")) {
            return true;
         }
         target = StaffSupport.findOnlinePlayer(args[0]).orElse(null);
         if (target == null) {
            StaffSupport.sendInvalidPlayer(sender);
            return true;
         }
      } else if (sender instanceof Player player) {
         target = player;
      } else {
         sender.sendMessage(StaffMessages.get("staff.usage-target", "#FF5555Usage: /fly <player>"));
         return true;
      }

      boolean enabled = toggleFlight(target);
      String name = target.getName();

      if (sender.equals(target)) {
         sender.sendMessage(StaffMessages.get(
            enabled ? "staff.fly-enabled-self" : "staff.fly-disabled-self",
            enabled ? "#00FC88Flight enabled." : "#FF5555Flight disabled."
         ));
      } else {
         sender.sendMessage(StaffSupport.replace(
            StaffMessages.get(
               enabled ? "staff.fly-enabled-other" : "staff.fly-disabled-other",
               enabled ? "#00FC88You enabled flight for #38C1FC%player%#00FC88." : "#FF5555You disabled flight for #38C1FC%player%#FF5555."
            ),
            "%player%",
            name
         ));
         target.sendMessage(StaffMessages.get(
            enabled ? "staff.fly-enabled-target" : "staff.fly-disabled-target",
            enabled ? "#00FC88A staff member enabled your flight." : "#FF5555A staff member disabled your flight."
         ));
      }

      return true;
   }

   static boolean toggleFlight(Player player) {
      boolean enabled = !player.getAllowFlight();
      player.setAllowFlight(enabled);
      player.setFlying(enabled);
      if (!enabled && player.getGameMode() == GameMode.SURVIVAL) {
         player.setFlying(false);
      }
      return enabled;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1 && sender.hasPermission("donutsmpcore.staff.others")) {
         return oOo0o0oOo0K.allOnlineNamesIncludingSender(sender, args[0]);
      }
      return Collections.emptyList();
   }
}
