package gg.drak.opendonut.serversettings;

import gg.drak.opendonut.util.LegacyColors;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class ServerSettingsCommand implements CommandExecutor {
   public static final String PERMISSION = "donutsmpcore.serversettings";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can open server settings."));
         return true;
      }
      if (!player.hasPermission(PERMISSION)) {
         player.sendMessage(LegacyColors.color("#FF5555You don't have permission to manage server settings."));
         return true;
      }
      if (ServerSettingsService.getInstance() == null) {
         player.sendMessage(LegacyColors.color("#FF5555Server settings are unavailable."));
         return true;
      }
      new ServerSettingsHubGui(player).open();
      return true;
   }
}
