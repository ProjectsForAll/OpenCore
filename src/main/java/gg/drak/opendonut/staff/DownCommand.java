package gg.drak.opendonut.staff;

import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class DownCommand implements CommandExecutor {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.down")) {
         return true;
      }
      if (!StaffSupport.requirePlayer(sender)) {
         return true;
      }

      Player player = (Player) sender;
      Location destination = LayerTeleportSupport.down(player).orElse(null);
      if (destination == null) {
         player.sendMessage(StaffMessages.get("staff.down-none", "#FF5555No layer below you."));
         return true;
      }

      StaffSupport.teleport(player, destination);
      player.sendMessage(StaffMessages.get("staff.down-success", "#00FC88Teleported down one layer."));
      return true;
   }
}
