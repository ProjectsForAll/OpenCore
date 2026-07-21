package gg.drak.opendonut.playtime;

import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class PlaytimeTopCommand implements CommandExecutor {
   public static final String PERMISSION = "donutsmpcore.playtime";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can open the playtime leaderboard."));
         return true;
      }
      if (!player.hasPermission(PERMISSION)) {
         player.sendMessage(LegacyColors.color("#FF5555You don't have permission to view playtime."));
         return true;
      }

      PlaytimeLeaderboards.openTop(player, () -> new PlaytimeGui(player, player.getUniqueId(), player.getName()).open());
      return true;
   }
}
