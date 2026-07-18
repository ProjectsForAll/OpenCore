package gg.drak.opendonut.claims;

import gg.drak.opendonut.util.LegacyColors;
import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class UnclaimCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.claims.unclaim";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can use this command."));
         return true;
      }
      if (!player.hasPermission(PERMISSION)) {
         player.sendMessage(LegacyColors.color("#FF5555You don't have permission to unclaim land."));
         return true;
      }

      ClaimsService service = ClaimsService.getInstance();
      if (service == null) {
         player.sendMessage(LegacyColors.color("#FF5555Claims are not enabled."));
         return true;
      }

      ClaimsService.ClaimResult result = service.unclaim(player);
      player.sendMessage(LegacyColors.color(result.success() ? "#00FC88" + result.message() : "#FF5555" + result.message()));
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      return Collections.emptyList();
   }
}
