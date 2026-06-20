package gg.drak.opendonut.staff;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.util.RayTraceResult;

public final class JumpCommand implements CommandExecutor {
   private static final double MAX_DISTANCE = 20.0D;

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, "donutsmpcore.staff.jump")) {
         return true;
      }
      if (!StaffSupport.requirePlayer(sender)) {
         return true;
      }

      Player player = (Player) sender;
      RayTraceResult trace = player.rayTraceBlocks(MAX_DISTANCE, FluidCollisionMode.NEVER);
      if (trace == null || trace.getHitBlock() == null) {
         player.sendMessage(StaffMessages.get("staff.jump-no-block", "#FF5555No block in range (max 20 blocks)."));
         return true;
      }

      Block block = trace.getHitBlock();
      Location destination = block.getLocation().add(0.5D, 1.0D, 0.5D);
      destination.setYaw(player.getLocation().getYaw());
      destination.setPitch(player.getLocation().getPitch());
      destination.setWorld(block.getWorld());

      StaffSupport.teleport(player, destination);
      player.sendMessage(StaffMessages.get("staff.jump-success", "#00FC88Jumped to the block you were looking at."));
      return true;
   }
}
