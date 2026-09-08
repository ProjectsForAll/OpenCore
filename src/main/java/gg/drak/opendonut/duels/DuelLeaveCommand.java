package gg.drak.opendonut.duels;

import gg.drak.opendonut.util.ChatText;
import skido.oOKo0oOo0K;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * /leave — forfeit and return both players to their pre-duel state.
 */
public class DuelLeaveCommand implements CommandExecutor {
   public DuelLeaveCommand() {
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         return true;
      }

      if (!oOKo0oOo0K.getInstance().isInDuel(player.getUniqueId())) {
         ChatText.sendActionBarAndChat(player, "#FF5555You are not in a duel!");
         return true;
      }

      oOKo0oOo0K.getInstance().forceLeave(player);
      ChatText.sendActionBarAndChat(player, "#AAAAAAYou left the duel.");
      return true;
   }
}
