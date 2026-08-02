package gg.drak.opendonut.commands;

import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import skido.KKo0KoOoOK;

/**
 * Opens the crates preview GUI (common crate rewards browser).
 */
public final class CratesCommand implements CommandExecutor {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("&cOnly players can use this command."));
         return true;
      }
      new KKo0KoOoOK(player).open();
      return true;
   }
}
