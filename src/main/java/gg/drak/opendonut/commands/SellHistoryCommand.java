package gg.drak.opendonut.commands;

import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import skido.o0o0o0KKoOK;

public final class SellHistoryCommand implements CommandExecutor {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("&cOnly players can use this command."));
         return true;
      }
      new o0o0o0KKoOK(player).open(1);
      return true;
   }
}
