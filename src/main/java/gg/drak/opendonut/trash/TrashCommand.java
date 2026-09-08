package gg.drak.opendonut.trash;

import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import gg.drak.opendonut.util.ChatText;

import java.util.Collections;
import java.util.List;

public final class TrashCommand implements CommandExecutor, TabCompleter {
   private static final String PERMISSION = "donutsmpcore.trash.use";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission(PERMISSION)) {
         sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to use this command."));
         return true;
      }
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can use this command."));
         return true;
      }

      new TrashGui(player).open();
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      return Collections.emptyList();
   }
}
