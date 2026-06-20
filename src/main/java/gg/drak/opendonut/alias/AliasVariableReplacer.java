package gg.drak.opendonut.alias;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class AliasVariableReplacer {
   private static final Pattern ARG_PATTERN = Pattern.compile("\\$(\\d+)(-?)");

   private AliasVariableReplacer() {
   }

   public static String replace(String input, CommandSender sender, String[] args) {
      if (input == null || input.isEmpty()) {
         return input;
      }

      String result = input;
      result = replacePlayerPlaceholders(result, sender);
      result = replaceArgPlaceholders(result, args);
      result = replacePlaceholderApi(result, sender);
      return result;
   }

   private static String replacePlayerPlaceholders(String input, CommandSender sender) {
      String result = input;
      if (sender instanceof Player player) {
         result = result.replace("[playerName]", player.getName());
         result = result.replace("[playername]", player.getName());
         result = result.replace("[nickName]", player.getDisplayName());
         result = result.replace("[currentX]", formatCoord(player.getLocation().getX()));
         result = result.replace("[currentY]", formatCoord(player.getLocation().getY()));
         result = result.replace("[currentZ]", formatCoord(player.getLocation().getZ()));
         result = result.replace("[currentWorld]", player.getWorld().getName());
         result = result.replace("[currentYaw]", Float.toString(player.getLocation().getYaw()));
         result = result.replace("[currentPitch]", Float.toString(player.getLocation().getPitch()));
      } else {
         result = result.replace("[playerName]", "Console");
         result = result.replace("[playername]", "Console");
      }
      result = result.replace("[randomPlayer]", randomPlayerName());
      return result;
   }

   private static String replaceArgPlaceholders(String input, String[] args) {
      String result = input;
      Matcher matcher = ARG_PATTERN.matcher(result);
      StringBuffer buffer = new StringBuffer();
      while (matcher.find()) {
         int index = Integer.parseInt(matcher.group(1)) - 1;
         boolean rest = !matcher.group(2).isEmpty();
         String replacement;
         if (rest) {
            replacement = joinArgs(args, index);
         } else if (index >= 0 && index < args.length) {
            replacement = args[index];
         } else {
            replacement = "";
         }
         matcher.appendReplacement(buffer, Matcher.quoteReplacement(replacement));
      }
      matcher.appendTail(buffer);
      return buffer.toString();
   }

   private static String replacePlaceholderApi(String input, CommandSender sender) {
      if (!Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
         return input;
      }
      if (sender instanceof Player player) {
         return PlaceholderAPI.setPlaceholders(player, input);
      }
      return PlaceholderAPI.setPlaceholders(null, input);
   }

   public static String randomPlayerName() {
      List<Player> players = new ArrayList<>();
      for (Player online : Bukkit.getOnlinePlayers()) {
         if (!online.hasPermission("cmi.scheduler.exclude")) {
            players.add(online);
         }
      }
      if (players.isEmpty()) {
         return "";
      }
      return players.get((int) (Math.random() * players.size())).getName();
   }

   private static String joinArgs(String[] args, int fromIndex) {
      if (fromIndex >= args.length) {
         return "";
      }
      StringBuilder builder = new StringBuilder();
      for (int i = fromIndex; i < args.length; i++) {
         if (i > fromIndex) {
            builder.append(' ');
         }
         builder.append(args[i]);
      }
      return builder.toString();
   }

   private static String formatCoord(double value) {
      if (value == (long) value) {
         return Long.toString((long) value);
      }
      return Double.toString(value);
   }

   public static Map<String, Boolean> evaluateStatements(List<String> lines, CommandSender sender, Player contextPlayer, String[] args) {
      Map<String, Boolean> results = new HashMap<>();
      for (String line : lines) {
         if (!line.startsWith("statement:")) {
            continue;
         }
         int end = line.indexOf('!');
         if (end <= "statement:".length()) {
            continue;
         }
         String statementName = line.substring("statement:".length(), end);
         String remainder = line.substring(end + 1).trim();
         boolean passed = SpecializedCommandEngine.evaluateConditionChain(remainder, sender, contextPlayer, args, results, false);
         results.put(statementName.toLowerCase(Locale.ROOT), passed);
      }
      return results;
   }
}
