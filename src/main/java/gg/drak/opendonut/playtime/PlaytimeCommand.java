package gg.drak.opendonut.playtime;

import gg.drak.opendonut.staff.StaffSupport;
import gg.drak.opendonut.staff.StaffTarget;
import gg.drak.opendonut.util.LegacyColors;
import gg.drak.opendonut.util.PlayerTabCompletion;
import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class PlaytimeCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.playtime";
   public static final String PERMISSION_OTHERS = "donutsmpcore.playtime.others";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can open the playtime GUI."));
         return true;
      }
      if (!player.hasPermission(PERMISSION)) {
         player.sendMessage(LegacyColors.color("#FF5555You don't have permission to view playtime."));
         return true;
      }

      if (args.length == 0) {
         new PlaytimeGui(player, player.getUniqueId(), player.getName()).open();
         return true;
      }

      if (!player.hasPermission(PERMISSION_OTHERS)) {
         player.sendMessage(LegacyColors.color("#FF5555You don't have permission to view other players' playtime."));
         return true;
      }

      StaffTarget target = StaffSupport.resolvePlayer(args[0]).orElse(null);
      if (target == null) {
         StaffSupport.sendInvalidPlayer(sender);
         return true;
      }

      new PlaytimeGui(player, target.uuid(), target.name()).open();
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length != 1 || !sender.hasPermission(PERMISSION_OTHERS)) {
         return Collections.emptyList();
      }
      return PlayerTabCompletion.onlineNames(args[0]);
   }
}
