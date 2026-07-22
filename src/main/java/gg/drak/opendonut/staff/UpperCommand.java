package gg.drak.opendonut.staff;

import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class UpperCommand implements CommandExecutor {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.upper")) {
         return true;
      }
      if (!StaffSupport.requirePlayer(sender)) {
         return true;
      }

      Player player = (Player) sender;
      Location destination = LayerTeleportSupport.upper(player).orElse(null);
      if (destination == null) {
         player.sendMessage(StaffMessages.get("staff.upper-none", "#FF5555No layer above you."));
         return true;
      }

      StaffSupport.teleport(player, destination);
      player.sendMessage(StaffMessages.get("staff.upper-success", "#00FC88Teleported up one layer."));
      return true;
   }
}
