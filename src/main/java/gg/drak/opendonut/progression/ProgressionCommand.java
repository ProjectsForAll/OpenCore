package gg.drak.opendonut.progression;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class ProgressionCommand implements CommandExecutor, TabCompleter {
   public static final String ADMIN_PERMISSION = "donutsmpcore.progression.admin";

   private final ProgressionService service;

   public ProgressionCommand(ProgressionService service) {
      this.service = service;
   }

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (args.length == 0 || args[0].equalsIgnoreCase("gui")) {
         if (!(sender instanceof Player player)) {
            sender.sendMessage(LegacyColors.color("#FF5555Only players can open the progression menu."));
            return true;
         }
         new ProgressionGui(player, player.getUniqueId(), player.getName()).open();
         return true;
      }

      String sub = args[0].toLowerCase(Locale.ROOT);
      if (sub.equals("stars")) {
         return this.handleStars(sender, args);
      }
      if (sub.equals("skills")) {
         return this.handleSkills(sender, args);
      }

      if (sender instanceof Player player) {
         new ProgressionGui(player, player.getUniqueId(), player.getName()).open();
      } else {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /progression stars get [player]"));
      }
      return true;
   }

   private boolean handleStars(CommandSender sender, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /progression stars <get|set|add|remove> [amount] [player]"));
         return true;
      }

      String action = args[1].toLowerCase(Locale.ROOT);
      if (action.equals("get")) {
         Target target = this.resolveTarget(sender, args, 2, false);
         if (target == null) {
            return true;
         }
         int stars = this.service.getStars(target.uuid());
         sender.sendMessage(LegacyColors.color(
            "#FFFFFF" + target.displayName() + " #FFD700has #00FC88" + stars + " #FFD700stars#AAAAAA."
         ));
         return true;
      }

      if (!sender.hasPermission(ADMIN_PERMISSION)) {
         sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to manage stars."));
         return true;
      }

      if (args.length < 3) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /progression stars <set|add|remove> <amount> [player]"));
         return true;
      }

      long amount;
      try {
         amount = Long.parseLong(args[2]);
      } catch (NumberFormatException exception) {
         sender.sendMessage(LegacyColors.color("#FF5555Invalid amount: #FFFFFF" + args[2]));
         return true;
      }

      Target target = this.resolveTarget(sender, args, 3, true);
      if (target == null) {
         return true;
      }

      switch (action) {
         case "set" -> {
            this.service.setStars(target.uuid(), target.displayName(), amount);
            sender.sendMessage(LegacyColors.color(
               "#FFD700Set #FFFFFF" + target.displayName() + "#AAAAAA's stars to #00FC88" + Math.max(0L, amount) + "#AAAAAA."
            ));
         }
         case "add" -> {
            this.service.addStars(target.uuid(), target.displayName(), amount);
            sender.sendMessage(LegacyColors.color(
               "#FFD700Added #00FC88" + amount + " #FFD700stars to #FFFFFF" + target.displayName() + "#AAAAAA."
            ));
         }
         case "remove" -> {
            this.service.removeStars(target.uuid(), target.displayName(), amount);
            sender.sendMessage(LegacyColors.color(
               "#FFD700Removed #00FC88" + amount + " #FFD700stars from #FFFFFF" + target.displayName() + "#AAAAAA."
            ));
         }
         default -> sender.sendMessage(LegacyColors.color("#FF5555Usage: /progression stars <get|set|add|remove> [amount] [player]"));
      }
      return true;
   }

   private boolean handleSkills(CommandSender sender, String[] args) {
      Target target = this.resolveTarget(sender, args, 1, false);
      if (target == null) {
         return true;
      }

      sender.sendMessage(LegacyColors.color("#38C1FC&lSkills for #FFFFFF" + target.displayName()));
      for (SkillType skill : SkillType.values()) {
         int level = this.service.getSkillLevel(target.uuid(), skill);
         double xp = this.service.getSkillXp(target.uuid(), skill);
         sender.sendMessage(LegacyColors.color(
            "#AAAAAA- #FFFFFF" + skill.getDisplayName() + "#AAAAAA: #00FC88Level " + level + " #AAAAAA(#FFFFFF" + (int) xp + " XP#AAAAAA)"
         ));
      }
      return true;
   }

   private Target resolveTarget(CommandSender sender, String[] args, int playerArgIndex, boolean adminAction) {
      if (args.length > playerArgIndex) {
         if (adminAction && !sender.hasPermission(ADMIN_PERMISSION)) {
            sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to manage other players."));
            return null;
         }

         OfflinePlayer offline = Bukkit.getOfflinePlayer(args[playerArgIndex]);
         if (!offline.hasPlayedBefore() && !offline.isOnline()) {
            sender.sendMessage(LegacyColors.color("#FF5555Player not found: #FFFFFF" + args[playerArgIndex]));
            return null;
         }

         String name = offline.getName() == null ? args[playerArgIndex] : offline.getName();
         return new Target(offline.getUniqueId(), name);
      }

      if (sender instanceof Player player) {
         return new Target(player.getUniqueId(), player.getName());
      }

      sender.sendMessage(LegacyColors.color("#FF5555Specify a player from console."));
      return null;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         return filterPrefix(List.of("gui", "stars", "skills"), args[0]);
      }

      if (args.length == 2 && args[0].equalsIgnoreCase("stars")) {
         List<String> actions = new ArrayList<>(List.of("get"));
         if (sender.hasPermission(ADMIN_PERMISSION)) {
            actions.addAll(List.of("set", "add", "remove"));
         }
         return filterPrefix(actions, args[1]);
      }

      if (args.length == 2 && args[0].equalsIgnoreCase("skills")) {
         return filterPrefix(onlineNames(), args[1]);
      }

      if (args.length == 3 && args[0].equalsIgnoreCase("stars") && !args[1].equalsIgnoreCase("get")) {
         return filterPrefix(List.of("1", "5", "10"), args[2]);
      }

      if (args.length == 3 && args[0].equalsIgnoreCase("stars") && args[1].equalsIgnoreCase("get")) {
         return filterPrefix(onlineNames(), args[2]);
      }

      if (args.length == 4 && args[0].equalsIgnoreCase("stars")) {
         return filterPrefix(onlineNames(), args[3]);
      }

      return Collections.emptyList();
   }

   private static List<String> filterPrefix(List<String> options, String prefix) {
      String lower = prefix.toLowerCase(Locale.ROOT);
      List<String> results = new ArrayList<>();
      for (String option : options) {
         if (option.toLowerCase(Locale.ROOT).startsWith(lower)) {
            results.add(option);
         }
      }
      return results;
   }

   private static List<String> onlineNames() {
      List<String> names = new ArrayList<>();
      for (Player player : Bukkit.getOnlinePlayers()) {
         names.add(player.getName());
      }
      return names;
   }

   private record Target(UUID uuid, String displayName) {
   }
}
