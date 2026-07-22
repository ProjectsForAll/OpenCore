package gg.drak.opendonut.staff;

import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class TopCommand implements CommandExecutor {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.top")) {
         return true;
      }
      if (!StaffSupport.requirePlayer(sender)) {
         return true;
      }

      Player player = (Player) sender;
      Location destination = LayerTeleportSupport.top(player).orElse(null);
      if (destination == null) {
         player.sendMessage(StaffMessages.get("staff.top-none", "#FF5555No solid block found above the void."));
         return true;
      }

      StaffSupport.teleport(player, destination);
      player.sendMessage(StaffMessages.get("staff.top-success", "#00FC88Teleported to the top."));
      return true;
   }
}
