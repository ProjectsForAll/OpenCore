package gg.drak.opendonut.staff;

import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class FreezeCommand implements CommandExecutor, TabCompleter {
   private final PlayerFreezeManager freezeManager = PlayerFreezeManager.getInstance();

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.freeze")) {
         return true;
      }

      if (args.length < 1) {
         sender.sendMessage(StaffMessages.get("staff.freeze-usage", "#FF5555Usage: /freeze <player>"));
         return true;
      }

      StaffTarget target = StaffSupport.resolvePlayer(args[0]).orElse(null);
      if (target == null) {
         StaffSupport.sendInvalidPlayer(sender);
         return true;
      }
      if (!target.isOnline()) {
         sender.sendMessage(StaffMessages.get("staff.online-only", "#FF5555That player must be online for this command."));
         return true;
      }

      Player onlineTarget = target.player().orElse(null);
      if (onlineTarget == null) {
         StaffSupport.sendInvalidPlayer(sender);
         return true;
      }

      String staffName = sender.getName();
      boolean frozen = freezeManager.toggleFreeze(onlineTarget, staffName);
      String name = target.name();

      if (frozen) {
         sender.sendMessage(StaffSupport.replace(
            StaffMessages.get("staff.freeze-enabled-staff", "#00FC88You froze #38C1FC%player%#00FC88."),
            "%player%",
            name
         ));
         onlineTarget.sendMessage(StaffMessages.get(
            "staff.freeze-enabled-target",
            "#FF5555You have been frozen by staff. Please wait for a staff member."
         ));
      } else {
         sender.sendMessage(StaffSupport.replace(
            StaffMessages.get("staff.freeze-disabled-staff", "#00FC88You unfroze #38C1FC%player%#00FC88."),
            "%player%",
            name
         ));
         onlineTarget.sendMessage(StaffMessages.get("staff.freeze-disabled-target", "#00FC88You have been unfrozen."));
      }

      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         return StaffSupport.tabCompletePlayerNames(sender, args[0]);
      }
      return Collections.emptyList();
   }
}
