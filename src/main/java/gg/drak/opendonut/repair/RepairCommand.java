package gg.drak.opendonut.repair;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import gg.drak.opendonut.util.PlayerTabCompletion;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
public final class RepairCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION_USE = "donutsmpcore.repair.use";
   public static final String PERMISSION_ALL = "donutsmpcore.repair.all";
   public static final String PERMISSION_OTHERS = "donutsmpcore.repair.others";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      boolean repairAll;
      String targetName;

      if (args.length == 0) {
         repairAll = false;
         targetName = null;
      } else if ("all".equalsIgnoreCase(args[0])) {
         repairAll = true;
         targetName = args.length >= 2 ? args[1] : null;
      } else if ("hand".equalsIgnoreCase(args[0])) {
         repairAll = false;
         targetName = args.length >= 2 ? args[1] : null;
      } else {
         repairAll = false;
         targetName = args[0];
      }

      String permission = repairAll ? PERMISSION_ALL : PERMISSION_USE;
      if (!sender.hasPermission(permission)) {
         sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to use this command."));
         return true;
      }

      Player target;
      if (targetName == null) {
         if (!(sender instanceof Player player)) {
            sender.sendMessage(LegacyColors.color("#FF5555Usage: /repair [hand|all] [player]"));
            return true;
         }
         target = player;
      } else {
         if (!sender.hasPermission(PERMISSION_OTHERS)) {
            sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to repair other players' items."));
            return true;
         }
         target = Bukkit.getPlayer(targetName);
         if (target == null || !target.isOnline()) {
            sender.sendMessage(LegacyColors.color("#FF5555Player not found."));
            return true;
         }
      }

      if (repairAll) {
         int count = RepairService.repairAll(target);
         sendAllResult(sender, target, count);
      } else {
         ItemStack hand = target.getInventory().getItemInMainHand();
         if (!RepairService.repairItem(hand)) {
            if (sender.equals(target)) {
               sender.sendMessage(LegacyColors.color("#FF5555Nothing to repair in your hand."));
            } else {
               sender.sendMessage(LegacyColors.color("#FF5555Nothing to repair in #38C1FC" + target.getName() + "#FF5555's hand."));
            }
            return true;
         }
         sendHandResult(sender, target);
      }

      return true;
   }

   private static void sendHandResult(CommandSender sender, Player target) {
      if (sender.equals(target)) {
         sender.sendMessage(LegacyColors.color("#00FC88Your held item has been repaired."));
         return;
      }

      sender.sendMessage(LegacyColors.color(
         "#00FC88Repaired the item in #38C1FC" + target.getName() + "#00FC88's hand."
      ));
      target.sendMessage(LegacyColors.color("#00FC88Your held item was repaired."));
   }

   private static void sendAllResult(CommandSender sender, Player target, int count) {
      if (count <= 0) {
         if (sender.equals(target)) {
            sender.sendMessage(LegacyColors.color("#FF5555Nothing to repair."));
         } else {
            sender.sendMessage(LegacyColors.color("#FF5555Nothing to repair for #38C1FC" + target.getName() + "#FF5555."));
         }
         return;
      }

      String countText = count + " item" + (count == 1 ? "" : "s");
      if (sender.equals(target)) {
         sender.sendMessage(LegacyColors.color("#00FC88Repaired #38C1FC" + countText + "#00FC88."));
         return;
      }

      sender.sendMessage(LegacyColors.color(
         "#00FC88Repaired #38C1FC" + countText + " #00FC88for #38C1FC" + target.getName() + "#00FC88."
      ));
      target.sendMessage(LegacyColors.color("#00FC88Your items were repaired (#38C1FC" + countText + "#00FC88)."));
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.hasPermission(PERMISSION_OTHERS)) {
         return Collections.emptyList();
      }

      if (args.length == 1) {
         String prefix = args[0].toLowerCase(Locale.ROOT);
         List<String> suggestions = new ArrayList<>();
         if (sender.hasPermission(PERMISSION_USE) && "hand".startsWith(prefix)) {
            suggestions.add("hand");
         }
         if (sender.hasPermission(PERMISSION_ALL) && "all".startsWith(prefix)) {
            suggestions.add("all");
         }
         if (sender.hasPermission(PERMISSION_OTHERS)) {
            suggestions.addAll(PlayerTabCompletion.onlineNamesIncludingSender(sender, args[0]));
         }
         return suggestions;
      }

      if (args.length == 2 && ("all".equalsIgnoreCase(args[0]) || "hand".equalsIgnoreCase(args[0]))) {
         return PlayerTabCompletion.onlineNamesIncludingSender(sender, args[1]);
      }

      return Collections.emptyList();
   }
}
