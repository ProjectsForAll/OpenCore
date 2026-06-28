package gg.drak.opendonut.credits;

import gg.drak.opendonut.credits.shop.CreditsShopGui;
import gg.drak.opendonut.staff.StaffSupport;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class CreditShopCommand implements CommandExecutor {
   private static final String USE_PERMISSION = "donutcredits.use";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, USE_PERMISSION)) {
         return true;
      }
      if (!StaffSupport.requirePlayer(sender)) {
         return true;
      }

      CreditsShopGui.main((Player) sender).open();
      return true;
   }
}
