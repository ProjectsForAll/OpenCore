package gg.drak.opendonut.staff;

import gg.drak.opendonut.staff.offline.StaffOfflineService;
import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class ExtinguishCommand implements CommandExecutor, TabCompleter {
   private static final String PERMISSION = "donutsmpcore.staff.extinguish";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, PERMISSION)) {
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
         sender.sendMessage(StaffMessages.get("staff.usage-target", "#FF5555Usage: /extinguish [player]"));
         return true;
      }

      StaffOfflineService offlineService = StaffOfflineService.getInstance();
      if (offlineService == null) {
         sender.sendMessage(StaffMessages.get("staff.unavailable", "#FF5555Staff services are unavailable."));
         return true;
      }

      offlineService.extinguish(target);
      String name = target.name();

      if (sender instanceof Player player && player.getUniqueId().equals(target.uuid())) {
         sender.sendMessage(StaffMessages.get("staff.extinguish-self", "#00FC88You have been extinguished."));
      } else {
         sender.sendMessage(StaffSupport.replace(
            StaffMessages.get("staff.extinguish-other", "#00FC88You extinguished #38C1FC%player%#00FC88."),
            "%player%",
            name
         ));
         if (target.isOnline()) {
            target.player().ifPresent(player ->
               player.sendMessage(StaffMessages.get("staff.extinguish-target", "#00FC88A staff member extinguished you."))
            );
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
