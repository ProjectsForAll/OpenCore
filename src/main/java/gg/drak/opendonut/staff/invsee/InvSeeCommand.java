package gg.drak.opendonut.staff.invsee;

import gg.drak.opendonut.staff.StaffSupport;
import gg.drak.opendonut.staff.StaffTarget;
import gg.drak.opendonut.util.LegacyColors;
import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class InvSeeCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.staff.invsee";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, PERMISSION)) {
         return true;
      }
      if (!StaffSupport.requirePlayer(sender)) {
         return true;
      }
      if (args.length < 1) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /" + label + " <player>"));
         return true;
      }

      Player viewer = (Player) sender;
      if (viewer.getName().equalsIgnoreCase(args[0])) {
         sender.sendMessage(LegacyColors.color("#FF5555You cannot open your own inventory with this command."));
         return true;
      }

      StaffTarget target = StaffSupport.resolvePlayer(args[0]).orElse(null);
      if (target == null) {
         StaffSupport.sendInvalidPlayer(sender);
         return true;
      }

      InvSeeGuiListener listener = InvSeeGuiListener.getInstance();
      if (listener == null || !listener.open(viewer, target)) {
         sender.sendMessage(LegacyColors.color("#FF5555Unable to open inventory for that player."));
         return true;
      }

      sender.sendMessage(LegacyColors.color("#00FC88You are editing #38C1FC" + target.name() + "#00FC88 inventory."));
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1 && sender.hasPermission(PERMISSION)) {
         return StaffSupport.tabCompletePlayerNames(sender, args[0]);
      }
      return Collections.emptyList();
   }
}
