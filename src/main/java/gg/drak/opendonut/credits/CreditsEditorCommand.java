package gg.drak.opendonut.credits;

import gg.drak.opendonut.credits.shop.CreditsEditorGui;
import gg.drak.opendonut.staff.StaffSupport;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class CreditsEditorCommand implements CommandExecutor {
   private static final String ADMIN_PERMISSION = "donutcredits.admin";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, ADMIN_PERMISSION)) {
         return true;
      }
      if (!StaffSupport.requirePlayer(sender)) {
         return true;
      }

      CreditsEditorGui.main((Player) sender).open();
      return true;
   }
}
