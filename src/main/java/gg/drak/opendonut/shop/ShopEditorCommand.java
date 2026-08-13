package gg.drak.opendonut.shop;

import gg.drak.opendonut.util.ChatPromptManager;
import gg.drak.opendonut.util.LegacyColors;
import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class ShopEditorCommand implements CommandExecutor, TabCompleter {
   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage("Only players can use this command.");
         return true;
      }
      if (!player.hasPermission("donutcore.admin")) {
         player.sendMessage(LegacyColors.color("#FF5555No permission."));
         return true;
      }

      ChatPromptManager.getInstance().cancel(player);
      if (args.length >= 1) {
         String shopId = ShopYamlStore.resolveShopId(args[0]);
         if (shopId == null) {
            player.sendMessage(LegacyColors.color("#FF5555Unknown shop: #FFAA00" + args[0]));
            return true;
         }
         ShopEditorGui.shopOptions(player, shopId).openShopOptions();
         return true;
      }

      ShopEditorGui.shopList(player, 0).openShopList();
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.hasPermission("donutcore.admin")) {
         return Collections.emptyList();
      }
      if (args.length == 1) {
         return ShopYamlStore.listCategoryShops().stream().filter(id -> id.startsWith(args[0].toLowerCase())).toList();
      }
      return Collections.emptyList();
   }
}
