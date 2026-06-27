package gg.drak.opendonut.staff;

import gg.drak.opendonut.staff.offline.StaffOfflineService;
import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class HealFeedCommand implements CommandExecutor, TabCompleter {
   private final boolean heal;

   public HealFeedCommand(boolean heal) {
      this.heal = heal;
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      String permission = heal ? "donutsmpcore.staff.heal" : "donutsmpcore.staff.feed";
      if (!StaffSupport.hasPermission(sender, permission)) {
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
         sender.sendMessage(StaffMessages.get("staff.usage-target", "#FF5555Usage: /%command% <player>"));
         return true;
      }

      StaffOfflineService offlineService = StaffOfflineService.getInstance();
      if (offlineService == null) {
         sender.sendMessage(StaffMessages.get("staff.unavailable", "#FF5555Staff services are unavailable."));
         return true;
      }

      if (heal) {
         offlineService.heal(target);
      } else {
         offlineService.feed(target);
      }

      String name = target.name();
      boolean self = sender instanceof Player player && player.getUniqueId().equals(target.uuid());

      if (self) {
         sender.sendMessage(StaffMessages.get(
            heal ? "staff.heal-self" : "staff.feed-self",
            heal ? "#00FC88You have been healed." : "#00FC88You have been fed."
         ));
      } else {
         sender.sendMessage(StaffSupport.replace(
            StaffMessages.get(
               heal ? "staff.heal-other" : "staff.feed-other",
               heal ? "#00FC88You healed #38C1FC%player%#00FC88." : "#00FC88You fed #38C1FC%player%#00FC88."
            ),
            "%player%",
            name
         ));
         if (target.isOnline()) {
            target.player().ifPresent(player -> player.sendMessage(StaffMessages.get(
               heal ? "staff.heal-target" : "staff.feed-target",
               heal ? "#00FC88You were healed by staff." : "#00FC88You were fed by staff."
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
