package gg.drak.opendonut.staff;

import gg.drak.opendonut.staff.offline.StaffOfflineService;
import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class FlyCommand implements CommandExecutor, TabCompleter {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.fly")) {
         return true;
      }

      StaffTarget target;
      if (args.length >= 1) {
         target = StaffSupport.resolveTarget(sender, args[0], sender.hasPermission("donutsmpcore.staff.others")).orElse(null);
         if (target == null) {
            if (sender.hasPermission("donutsmpcore.staff.others")) {
               StaffSupport.sendInvalidPlayer(sender);
            }
            return true;
         }
      } else if (sender instanceof Player player) {
         target = new StaffTarget(player, player);
      } else {
         sender.sendMessage(StaffMessages.get("staff.usage-target", "#FF5555Usage: /fly <player>"));
         return true;
      }

      StaffOfflineService offlineService = StaffOfflineService.getInstance();
      if (offlineService == null) {
         sender.sendMessage(StaffMessages.get("staff.unavailable", "#FF5555Staff services are unavailable."));
         return true;
      }

      boolean enabled = offlineService.toggleFly(target);
      String name = target.name();
      boolean self = sender instanceof Player player && player.getUniqueId().equals(target.uuid());

      if (self) {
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
         if (target.isOnline()) {
            target.player().ifPresent(player -> player.sendMessage(StaffMessages.get(
               enabled ? "staff.fly-enabled-target" : "staff.fly-disabled-target",
               enabled ? "#00FC88A staff member enabled your flight." : "#FF5555A staff member disabled your flight."
            )));
         } else {
            StaffSupport.sendOfflineApplied(sender, name);
         }
      }

      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1 && sender.hasPermission("donutsmpcore.staff.others")) {
         return StaffSupport.tabCompletePlayerNames(sender, args[0]);
      }
      return Collections.emptyList();
   }
}
