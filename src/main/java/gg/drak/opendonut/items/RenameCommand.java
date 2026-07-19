package gg.drak.opendonut.items;

import gg.drak.opendonut.util.LegacyColors;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class RenameCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutitems.rename";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can use this command."));
         return true;
      }
      if (!player.hasPermission(PERMISSION)) {
         player.sendMessage(LegacyColors.color("#FF5555You don't have permission to use this command."));
         return true;
      }
      if (args.length < 1) {
         player.sendMessage(LegacyColors.color("#FF5555Usage: /rename <name> &8or &c/rename clear"));
         return true;
      }

      ItemStack hand = player.getInventory().getItemInMainHand();
      if (hand == null || hand.getType().isAir() || hand.getAmount() <= 0) {
         player.sendMessage(LegacyColors.color("#FF5555Hold an item to rename."));
         return true;
      }

      ItemMeta meta = hand.getItemMeta();
      if (meta == null) {
         player.sendMessage(LegacyColors.color("#FF5555That item cannot be renamed."));
         return true;
      }

      if (isClear(args[0]) && args.length == 1) {
         meta.setDisplayName(null);
         hand.setItemMeta(meta);
         player.getInventory().setItemInMainHand(hand);
         player.sendMessage(LegacyColors.color("#00FC88Cleared the custom name from your item."));
         return true;
      }

      String rawName = String.join(" ", args);
      String filtered = RenameFormatFilter.apply(player, rawName);
      if (filtered.isBlank()) {
         player.sendMessage(LegacyColors.color("#FF5555That name is empty after removing disallowed formatting."));
         return true;
      }

      String colored = LegacyColors.color(filtered);
      meta.setDisplayName(colored);
      hand.setItemMeta(meta);
      player.getInventory().setItemInMainHand(hand);
      player.sendMessage(LegacyColors.color("#00FC88Renamed your item to " + colored + "#00FC88."));
      return true;
   }

   private static boolean isClear(String token) {
      String normalized = token.toLowerCase(Locale.ROOT);
      return normalized.equals("clear")
         || normalized.equals("reset")
         || normalized.equals("off")
         || normalized.equals("none");
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.hasPermission(PERMISSION) || args.length != 1) {
         return Collections.emptyList();
      }
      String prefix = args[0].toLowerCase(Locale.ROOT);
      return List.of("clear", "reset").stream()
         .filter(value -> value.startsWith(prefix))
         .toList();
   }
}
