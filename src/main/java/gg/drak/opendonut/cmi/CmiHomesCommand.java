package gg.drak.opendonut.cmi;

import gg.drak.opendonut.util.LegacyColors;
import gg.drak.opendonut.util.PlayerTabCompletion;
import gg.drak.opendonut.cmi.CmiHomesRepository.CmiPlayerHomes;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import gg.drak.opendonut.util.ChatText;
public final class CmiHomesCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donuthomes.cmi";

   private final CmiHomesService service;

   public CmiHomesCommand(CmiHomesService service) {
      this.service = service;
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage("Only players can use this command.");
         return true;
      }

      if (!player.hasPermission(PERMISSION)) {
         player.sendMessage(LegacyColors.color("#FF5555You don't have permission to use this command."));
         return true;
      }

      if (!service.isAvailable()) {
         player.sendMessage(LegacyColors.color(
            "#FF5555CMI homes are unavailable. Install CMI or place cmi.sqlite.db at plugins/CMI/cmi.sqlite.db"
         ));
         return true;
      }

      Optional<CmiPlayerHomes> homes;
      if (args.length == 0) {
         homes = service.resolveHomes(player.getUniqueId());
         if (homes.isEmpty()) {
            player.sendMessage(LegacyColors.color("#FF5555No CMI player record found for your account."));
            return true;
         }
      } else {
         homes = service.resolveHomes(args[0]);
         if (homes.isEmpty()) {
            player.sendMessage(LegacyColors.color("#FF5555No CMI data found for #FFFFFF" + args[0] + "#FF5555."));
            return true;
         }
      }

      CmiPlayerHomes playerHomes = homes.get();
      new CmiHomesGui(player, playerHomes.username(), playerHomes.homes()).open();
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.hasPermission(PERMISSION) || args.length != 1) {
         return Collections.emptyList();
      }
      return PlayerTabCompletion.onlineNamesExcludingSender(sender, args[0]);
   }
}
