package gg.drak.opendonut.credits;

import gg.drak.opendonut.staff.StaffSupport;
import gg.drak.opendonut.staff.StaffTarget;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class CreditsCommand implements CommandExecutor, TabCompleter {
   private static final String USE_PERMISSION = "donutcredits.use";
   private static final String PAY_PERMISSION = "donutcredits.pay";
   private static final String ADMIN_PERMISSION = "donutcredits.admin";

   private static final List<String> ADMIN_SUBCOMMANDS = List.of("set", "add", "remove");
   private static final List<String> PAY_SUBCOMMANDS = List.of("pay", "ask", "accept", "deny");
   private static final List<String> ALL_SUBCOMMANDS;

   static {
      ArrayList<String> combined = new ArrayList<>(ADMIN_SUBCOMMANDS);
      combined.addAll(PAY_SUBCOMMANDS);
      combined.add("get");
      ALL_SUBCOMMANDS = Collections.unmodifiableList(combined);
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission(USE_PERMISSION)) {
         sender.sendMessage(CreditsMessages.get("no-permission", "#FF5555You don't have permission to use this command."));
         return true;
      }

      if (args.length == 0) {
         return this.showBalance(sender, sender instanceof Player player ? player.getName() : null);
      }

      String sub = args[0].toLowerCase(Locale.ROOT);
      if (ADMIN_SUBCOMMANDS.contains(sub)) {
         return this.handleAdmin(sender, sub, args);
      }
      if (PAY_SUBCOMMANDS.contains(sub)) {
         return this.handlePayFlow(sender, sub, args);
      }
      if ("get".equals(sub)) {
         return this.handleGet(sender, args);
      }

      return this.showBalance(sender, args[0]);
   }

   private boolean handleGet(CommandSender sender, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /credits get <player>"));
         return true;
      }
      return this.showBalance(sender, args[1]);
   }

   private boolean showBalance(CommandSender sender, String playerName) {
      if (playerName == null || playerName.isBlank()) {
         sender.sendMessage(CreditsMessages.get("players-only", "#FF5555Only players can check their own balance without specifying a player."));
         return true;
      }

      StaffTarget target = StaffSupport.resolvePlayer(playerName).orElse(null);
      if (target == null) {
         StaffSupport.sendInvalidPlayer(sender);
         return true;
      }

      CreditsManager manager = CreditsManager.getInstance();
      String formatted = manager.format(manager.getBalance(target.offline()));
      String name = target.name();

      if (sender instanceof Player player && player.getUniqueId().equals(target.uuid())) {
         sender.sendMessage(CreditsMessages.replace(
            CreditsMessages.get("balance", "#AAAAAAYou have #FFD700%amount% #AAAAAAcredits."),
            "%amount%", formatted
         ));
      } else {
         sender.sendMessage(CreditsMessages.replace(
            CreditsMessages.get("balance-other", "#00A6FF%player% #AAAAAAhas #FFD700%amount% #AAAAAAcredits."),
            "%player%", name
         ).replace("%amount%", formatted));
      }
      return true;
   }

   private boolean handleAdmin(CommandSender sender, String sub, String[] args) {
      if (!sender.hasPermission(ADMIN_PERMISSION)) {
         sender.sendMessage(CreditsMessages.get("no-permission", "#FF5555You don't have permission to use this command."));
         return true;
      }
      if (args.length < 3) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /credits " + sub + " <player> <amount>"));
         return true;
      }

      StaffTarget target = StaffSupport.resolvePlayer(args[1]).orElse(null);
      if (target == null) {
         StaffSupport.sendInvalidPlayer(sender);
         return true;
      }

      long amount = this.parseAmount(args[2]);
      if (amount < 0L) {
         sender.sendMessage(CreditsMessages.get("invalid-amount", "#FF5555Invalid amount."));
         return true;
      }

      CreditsManager manager = CreditsManager.getInstance();
      String name = target.offline().getName() == null ? args[1] : target.offline().getName();
      boolean success = switch (sub) {
         case "set" -> manager.setBalance(target.uuid(), name, amount);
         case "add" -> amount > 0L && manager.addCredits(target.uuid(), name, amount);
         case "remove" -> amount > 0L && manager.removeCredits(target.uuid(), name, amount);
         default -> false;
      };

      if (!success) {
         sender.sendMessage(CreditsMessages.get("admin-failed", "#FF5555Failed to update credits."));
         return true;
      }

      sender.sendMessage(CreditsMessages.replace(
         CreditsMessages.get("admin-success", "#00FC88Updated #00A6FF%player%#00FC88's credits. New balance: #FFD700%amount%"),
         "%player%", target.name()
      ).replace("%amount%", manager.format(manager.getBalance(target.uuid()))));
      return true;
   }

   private boolean handlePayFlow(CommandSender sender, String sub, String[] args) {
      if (!sender.hasPermission(PAY_PERMISSION)) {
         sender.sendMessage(CreditsMessages.get("no-permission", "#FF5555You don't have permission to use this command."));
         return true;
      }
      if (!StaffSupport.requirePlayer(sender)) {
         return true;
      }

      Player player = (Player) sender;
      CreditsManager manager = CreditsManager.getInstance();

      if ("accept".equals(sub)) {
         CreditsPaymentRequestManager.getInstance().accept(player);
         return true;
      }
      if ("deny".equals(sub)) {
         CreditsPaymentRequestManager.getInstance().deny(player);
         return true;
      }

      if (args.length < 3) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /credits " + sub + " <player> <amount>"));
         return true;
      }

      Player target = Bukkit.getPlayer(args[1]);
      if (target == null || !target.isOnline()) {
         StaffSupport.sendInvalidPlayer(sender);
         return true;
      }

      long amount = this.parseAmount(args[2]);
      if (amount <= 0L) {
         sender.sendMessage(CreditsMessages.get("invalid-amount", "#FF5555Invalid amount."));
         return true;
      }

      if ("pay".equals(sub)) {
         if (manager.getBalance(player) < amount) {
            sender.sendMessage(CreditsMessages.get("insufficient", "#FF5555You don't have enough credits."));
            return true;
         }
         if (!manager.transfer(player.getUniqueId(), player.getName(), target.getUniqueId(), target.getName(), amount)) {
            sender.sendMessage(CreditsMessages.get("pay-failed", "#FF5555Payment failed."));
            return true;
         }

         String formatted = manager.format(amount);
         player.sendMessage(CreditsMessages.replace(
            CreditsMessages.get("pay-success", "#AAAAAAYou paid #00A6FF%player% #FFD700%amount% #AAAAAAcredits."),
            "%player%", target.getName()
         ).replace("%amount%", formatted));
         target.sendMessage(CreditsMessages.replace(
            CreditsMessages.get("pay-received", "#AAAAAAYou received #FFD700%amount% #AAAAAAcredits from #00A6FF%player%#AAAAAA."),
            "%player%", player.getName()
         ).replace("%amount%", formatted));
         return true;
      }

      if ("ask".equals(sub)) {
         if (manager.getBalance(player) < amount) {
            sender.sendMessage(CreditsMessages.get("insufficient", "#FF5555You don't have enough credits."));
            return true;
         }
         if (!CreditsPaymentRequestManager.getInstance().sendRequest(player, target, amount)) {
            sender.sendMessage(CreditsMessages.get("ask-failed", "#FF5555Could not send that credit request."));
         }
         return true;
      }

      return true;
   }

   private long parseAmount(String input) {
      try {
         return Long.parseLong(input);
      } catch (NumberFormatException exception) {
         return -1L;
      }
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         ArrayList<String> options = new ArrayList<>();
         options.add("get");
         if (sender.hasPermission(PAY_PERMISSION)) {
            options.addAll(PAY_SUBCOMMANDS);
         }
         if (sender.hasPermission(ADMIN_PERMISSION)) {
            options.addAll(ADMIN_SUBCOMMANDS);
         }
         return filter(options, args[0]);
      }

      if (args.length == 2) {
         String sub = args[0].toLowerCase(Locale.ROOT);
         if (ALL_SUBCOMMANDS.contains(sub) && !"accept".equals(sub) && !"deny".equals(sub)) {
            return filter(
               Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList()),
               args[1]
            );
         }
      }

      if (args.length == 3 && (ADMIN_SUBCOMMANDS.contains(args[0].toLowerCase(Locale.ROOT))
         || "pay".equalsIgnoreCase(args[0])
         || "ask".equalsIgnoreCase(args[0]))) {
         return filter(List.of("1", "10", "100", "1000"), args[2]);
      }

      return Collections.emptyList();
   }

   private static List<String> filter(List<String> options, String prefix) {
      String lower = prefix.toLowerCase(Locale.ROOT);
      return options.stream()
         .filter(option -> option.toLowerCase(Locale.ROOT).startsWith(lower))
         .collect(Collectors.toList());
   }
}
