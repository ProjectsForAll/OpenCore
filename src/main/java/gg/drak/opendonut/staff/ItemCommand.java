package gg.drak.opendonut.staff;

import gg.drak.opendonut.util.LegacyColors;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import gg.drak.opendonut.util.PlayerTabCompletion;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import gg.drak.opendonut.util.ChatText;
public final class ItemCommand implements CommandExecutor, TabCompleter {
   private static final String PERMISSION = "donutsmpcore.staff.item";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!StaffSupport.hasPermission(sender, PERMISSION)) {
         return true;
      }
      if (args.length < 1) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /i <item> [amount] [player]"));
         return true;
      }

      ParsedArgs parsed = parseArgs(sender, args);
      if (parsed == null) {
         return true;
      }

      ItemStack stack = new ItemStack(parsed.material(), parsed.amount());
      parsed.target().getInventory().addItem(stack);

      if (sender.equals(parsed.target())) {
         sender.sendMessage(LegacyColors.color(
            "#00FC88Gave yourself #38C1FC" + parsed.amount() + "x " + parsed.material().name().toLowerCase(Locale.ROOT) + "#00FC88."
         ));
      } else {
         sender.sendMessage(LegacyColors.color(
            "#00FC88Gave #38C1FC" + parsed.target().getName() + " #00FC88"
               + parsed.amount() + "x #38C1FC" + parsed.material().name().toLowerCase(Locale.ROOT) + "#00FC88."
         ));
         parsed.target().sendMessage(LegacyColors.color(
            "#AAAAAAA staff member gave you #38C1FC" + parsed.amount() + "x " + parsed.material().name().toLowerCase(Locale.ROOT) + "#AAAAAA."
         ));
      }

      return true;
   }

   private ParsedArgs parseArgs(CommandSender sender, String[] args) {
      Material material = resolveMaterial(args[0]);
      if (material == null || material.isAir()) {
         sender.sendMessage(LegacyColors.color("#FF5555Unknown item: " + args[0]));
         return null;
      }

      if (args.length == 1) {
         if (!(sender instanceof Player player)) {
            sender.sendMessage(StaffMessages.get("staff.players-only", "#FF5555Only players can use this command."));
            return null;
         }
         return new ParsedArgs(player, material, 1);
      }

      if (args.length == 2) {
         Integer amount = parseAmount(args[1]);
         if (amount != null) {
            if (!(sender instanceof Player player)) {
               sender.sendMessage(StaffMessages.get("staff.players-only", "#FF5555Only players can use this command."));
               return null;
            }
            return new ParsedArgs(player, material, amount);
         }

         Player target = resolveTarget(sender, args[1]);
         if (target == null) {
            return null;
         }
         return new ParsedArgs(target, material, 1);
      }

      Integer amount = parseAmount(args[1]);
      if (amount == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Invalid amount: " + args[1]));
         return null;
      }

      Player target = resolveTarget(sender, args[2]);
      if (target == null) {
         return null;
      }
      return new ParsedArgs(target, material, amount);
   }

   private Player resolveTarget(CommandSender sender, String name) {
      if (!sender.hasPermission("donutsmpcore.staff.others")) {
         StaffSupport.hasPermission(sender, "donutsmpcore.staff.others");
         return null;
      }
      Player target = StaffSupport.findOnlinePlayer(name).orElse(null);
      if (target == null) {
         StaffSupport.sendInvalidPlayer(sender);
      }
      return target;
   }

   private static Material resolveMaterial(String token) {
      Material material = Material.matchMaterial(token.toUpperCase(Locale.ROOT));
      if (material != null) {
         return material;
      }
      return Material.matchMaterial(token.toUpperCase(Locale.ROOT).replace(' ', '_'));
   }

   private static Integer parseAmount(String token) {
      try {
         int amount = Integer.parseInt(token);
         if (amount < 1 || amount > 6400) {
            return null;
         }
         return amount;
      } catch (NumberFormatException ex) {
         return null;
      }
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.hasPermission(PERMISSION)) {
         return Collections.emptyList();
      }

      if (args.length == 1) {
         String prefix = args[0].toUpperCase(Locale.ROOT);
         return Arrays.stream(Material.values())
            .filter(material -> !material.isAir())
            .map(material -> material.name().toLowerCase(Locale.ROOT))
            .filter(name -> name.startsWith(prefix.toLowerCase(Locale.ROOT)))
            .sorted()
            .limit(50)
            .toList();
      }

      if (args.length == 2) {
         if (parseAmount(args[1]) != null || args[1].isEmpty()) {
            return List.of("1", "16", "32", "64");
         }
         if (sender.hasPermission("donutsmpcore.staff.others")) {
            return PlayerTabCompletion.onlineNamesIncludingSender(sender, args[1]);
         }
      }

      if (args.length == 3 && sender.hasPermission("donutsmpcore.staff.others")) {
         return PlayerTabCompletion.onlineNamesIncludingSender(sender, args[2]);
      }

      return Collections.emptyList();
   }

   private record ParsedArgs(Player target, Material material, int amount) {
   }
}
