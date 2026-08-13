package gg.drak.opendonut.shop.virtual;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import gg.drak.opendonut.util.LegacyColors;

public final class VirtualShopCommand implements CommandExecutor {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage("Only players can use this command.");
         return true;
      }
      if (args.length >= 1) {
         VirtualShop shop = VirtualShopRegistry.get().shop(args[0]);
         if (shop == null) {
            shop = VirtualShopRegistry.get().shopByAlias(args[0]);
         }
         if (shop != null) {
            CentralShopMenu.openShop(player, shop, 1);
            return true;
         }
         player.sendMessage(LegacyColors.color("#FF5555Unknown shop: #FFAA00" + args[0]));
         return true;
      }
      CentralShopMenu.open(player);
      return true;
   }
}
