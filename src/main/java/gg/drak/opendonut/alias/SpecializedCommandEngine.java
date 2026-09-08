package gg.drak.opendonut.alias;

import gg.drak.opendonut.util.LegacyColors;
import gg.drak.opendonut.DonutSMPCore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import gg.drak.opendonut.util.ChatText;
import skido.oOKoOoOK;

public final class SpecializedCommandEngine {
   private static final Pattern PREFIX_PATTERN = Pattern.compile("([a-zA-Z]+(?::[^!]+)?!)");
   private static final Map<String, Long> playerCooldowns = new ConcurrentHashMap<>();
   private static final Map<String, Long> sourceCooldowns = new ConcurrentHashMap<>();
   private static final Map<String, Long> globalCooldowns = new ConcurrentHashMap<>();
   private static final Map<String, Boolean> statementResults = new ConcurrentHashMap<>();

   private SpecializedCommandEngine() {
   }

   public static ExecutionResult executeLines(
      List<String> lines,
      CommandSender sender,
      Player contextPlayer,
      String[] args,
      String aliasName,
      String sourceId
   ) {
      Map<String, Boolean> statements = AliasVariableReplacer.evaluateStatements(lines, sender, contextPlayer, args);
      ExecutionResult result = new ExecutionResult(true, false);
      List<String> pending = new ArrayList<>(lines);
      int index = 0;

      while (index < pending.size()) {
         String rawLine = pending.get(index++);
         if (rawLine.startsWith("statement:")) {
            continue;
         }

         ParsedLine parsed = parseLine(rawLine);
         if (parsed == null) {
            continue;
         }

         if (parsed.type() == LineType.IF_STATEMENT) {
            boolean passed = Boolean.TRUE.equals(statements.get(parsed.statementName().toLowerCase(Locale.ROOT)));
            if (parsed.inverted() != passed) {
               continue;
            }
            if (parsed.stopOnMatch()) {
               return new ExecutionResult(true, true);
            }
            continue;
         }

         if (parsed.type() == LineType.DELAY) {
            double seconds = parsed.delaySeconds();
            String delayName = parsed.delayName();
            List<String> remaining = new ArrayList<>(pending.subList(index, pending.size()));
            scheduleDelayed(sender, contextPlayer, args, aliasName, sourceId, remaining, seconds, delayName);
            return new ExecutionResult(true, false);
         }

         if (parsed.type() == LineType.STOP_DELAY) {
            DelayScheduler.cancel(parsed.delayName());
            continue;
         }

         ExecutionContext context = new ExecutionContext(sender, contextPlayer, args, aliasName, sourceId, statements);
         boolean passed = evaluateConditionChain(parsed.conditionText(), sender, contextPlayer, args, statements, false);
         if (!passed) {
            if (parsed.cancelRemaining()) {
               return new ExecutionResult(false, true);
            }
            continue;
         }

         executeAction(parsed, context);
         if (parsed.stopOnMatch()) {
            return new ExecutionResult(true, true);
         }
      }

      return result;
   }

   static boolean evaluateConditionChain(
      String conditionText,
      CommandSender sender,
      Player contextPlayer,
      String[] args,
      Map<String, Boolean> statements,
      boolean fromStatement
   ) {
      if (conditionText == null || conditionText.isBlank()) {
         return true;
      }

      int cursor = 0;
      while (cursor < conditionText.length()) {
         Matcher matcher = PREFIX_PATTERN.matcher(conditionText.substring(cursor));
         if (!matcher.find()) {
            break;
         }

         String token = matcher.group(1);
         cursor += matcher.end();
         ConditionToken parsed = parseConditionToken(token);
         if (parsed == null) {
            continue;
         }

         if ("if".equals(parsed.type())) {
            boolean passed = Boolean.TRUE.equals(statements.get(parsed.value().toLowerCase(Locale.ROOT)));
            if (parsed.inverted() != passed) {
               return false;
            }
            continue;
         }

         boolean passed = evaluateCondition(parsed, sender, contextPlayer, args);
         if (parsed.inverted()) {
            passed = !passed;
         }
         if (!passed) {
            if (parsed.notifyFailure()) {
               sendConditionFailure(sender, parsed);
            }
            return false;
         }
      }

      return true;
   }

   private static void executeAction(ParsedLine parsed, ExecutionContext context) {
      String commandText = AliasVariableReplacer.replace(parsed.commandText(), context.sender(), context.args());
      if (commandText == null || commandText.isBlank()) {
         return;
      }

      switch (parsed.actionType()) {
         case MSG -> sendMessage(parseTargetAndMessage(commandText, context), context);
         case BROADCAST -> Bukkit.broadcastMessage(LegacyColors.color(stripLeadingBang(commandText)));
         case ACTIONBAR -> sendActionBar(context, LegacyColors.color(stripLeadingBang(commandText)));
         case TITLE -> sendTitle(context, LegacyColors.color(stripLeadingBang(commandText)), null);
         case SUBTITLE -> sendTitle(context, null, LegacyColors.color(stripLeadingBang(commandText)));
         case KICKALL -> {
            String message = LegacyColors.color(stripLeadingBang(commandText));
            for (Player online : Bukkit.getOnlinePlayers()) {
               online.kickPlayer(message);
            }
         }
         case ALL_PLAYERS -> {
            String template = commandText.replace("[allPlayers]", "%player%");
            for (Player online : Bukkit.getOnlinePlayers()) {
               dispatch(template.replace("%player%", online.getName()), context.withSender(online));
            }
         }
         case CLOSE_INV -> {
            if (context.contextPlayer() != null) {
               context.contextPlayer().closeInventory();
            }
         }
         case AS_CONSOLE -> dispatch(stripLeadingBang(commandText), context.withConsoleSender());
         case AS_PLAYER -> {
            if (context.contextPlayer() != null) {
               dispatch(stripLeadingBang(commandText), context.withSender(context.contextPlayer()));
            }
         }
         case AS_FAKE_OP -> {
            if (context.contextPlayer() != null) {
               Player player = context.contextPlayer();
               boolean wasOp = player.isOp();
               try {
                  player.setOp(true);
                  dispatch(stripLeadingBang(commandText), context.withSender(player));
               } finally {
                  player.setOp(wasOp);
               }
            }
         }
         case RAW_PLACEHOLDERS -> dispatch(stripLeadingBang(commandText), context);
         case RAW_COLORS -> dispatch(stripLeadingBang(commandText), context);
         default -> dispatch(stripLeadingBang(commandText), context);
      }
   }

   private static void dispatch(String command, ExecutionContext context) {
      if (command == null || command.isBlank()) {
         return;
      }
      CommandSender executor = context.effectiveSender();
      Bukkit.dispatchCommand(executor, command.startsWith("/") ? command.substring(1) : command);
   }

   private static ParsedLine parseLine(String rawLine) {
      String line = rawLine.trim();
      if (line.isEmpty()) {
         return null;
      }

      if (line.startsWith("if:")) {
         int end = line.indexOf('!');
         if (end <= 3) {
            return null;
         }
         String statementName = line.substring(3, end);
         boolean inverted = statementName.endsWith("@");
         if (inverted) {
            statementName = statementName.substring(0, statementName.length() - 1);
         }
         boolean stop = statementName.endsWith("~");
         if (stop) {
            statementName = statementName.substring(0, statementName.length() - 1);
         }
         return new ParsedLine(LineType.IF_STATEMENT, null, null, 0, null, null, statementName, inverted, stop, false, false, ActionType.DEFAULT, "");
      }

      if (line.startsWith("delay!")) {
         String remainder = line.substring("delay!".length()).trim();
         String[] parts = remainder.split("\\s+", 2);
         double seconds = Double.parseDouble(parts[0]);
         String name = parts.length > 1 ? parts[1] : null;
         return new ParsedLine(LineType.DELAY, null, null, seconds, name, null, null, false, false, false, false, ActionType.DEFAULT, "");
      }

      if (line.startsWith("stopdelay:")) {
         int end = line.indexOf('!');
         if (end <= "stopdelay:".length()) {
            return null;
         }
         return new ParsedLine(LineType.STOP_DELAY, null, null, 0, line.substring("stopdelay:".length(), end), null, null, false, false, false, false, ActionType.DEFAULT, "");
      }

      String conditionText = "";
      String remainder = line;
      Matcher matcher = PREFIX_PATTERN.matcher(line);
      int lastEnd = 0;
      ActionType actionType = ActionType.DEFAULT;
      String actionPrefix = null;

      while (matcher.find()) {
         String token = matcher.group(1);
         ConditionToken condition = parseConditionToken(token);
         if (condition != null && isConditionType(condition.type())) {
            lastEnd = matcher.end();
            continue;
         }

         ActionType detected = detectActionType(token);
         if (detected != ActionType.DEFAULT) {
            actionPrefix = token;
            actionType = detected;
            lastEnd = matcher.end();
            break;
         }
         break;
      }

      if (lastEnd > 0) {
         conditionText = line.substring(0, lastEnd).trim();
         remainder = line.substring(lastEnd).trim();
      }

      boolean cancelRemaining = conditionText.contains("#");
      boolean notifyFailure = conditionText.contains("?");
      boolean stopOnMatch = conditionText.contains("~");

      return new ParsedLine(
         LineType.COMMAND,
         conditionText,
         actionPrefix,
         0,
         null,
         remainder,
         null,
         false,
         stopOnMatch,
         cancelRemaining,
         notifyFailure,
         actionType,
         remainder
      );
   }

   private static ConditionToken parseConditionToken(String token) {
      if (!token.endsWith("!")) {
         return null;
      }
      String body = token.substring(0, token.length() - 1);
      boolean inverted = body.endsWith("@");
      if (inverted) {
         body = body.substring(0, body.length() - 1);
      }
      boolean notifyFailure = body.endsWith("?");
      if (notifyFailure) {
         body = body.substring(0, body.length() - 1);
      }
      boolean cancelRemaining = body.endsWith("#");
      if (cancelRemaining) {
         body = body.substring(0, body.length() - 1);
      }
      boolean stopOnMatch = body.endsWith("~");
      if (stopOnMatch) {
         body = body.substring(0, body.length() - 1);
      }

      int colon = body.indexOf(':');
      if (colon < 0) {
         return new ConditionToken(body.toLowerCase(Locale.ROOT), "", inverted, notifyFailure, cancelRemaining, stopOnMatch);
      }
      return new ConditionToken(
         body.substring(0, colon).toLowerCase(Locale.ROOT),
         body.substring(colon + 1),
         inverted,
         notifyFailure,
         cancelRemaining,
         stopOnMatch
      );
   }

   private static boolean evaluateCondition(ConditionToken token, CommandSender sender, Player contextPlayer, String[] args) {
      Player player = contextPlayer != null ? contextPlayer : (sender instanceof Player p ? p : null);
      String value = AliasVariableReplacer.replace(token.value(), sender, args);

      return switch (token.type()) {
         case "perm", "bperm" -> player != null && player.hasPermission(value);
         case "moneycost", "hasmoney" -> checkMoney(player, value, "moneycost".equals(token.type()));
         case "expcost", "hasexp" -> checkExp(player, value, "expcost".equals(token.type()));
         case "item", "exactitem", "hasitem", "hasexactitem" -> checkItem(player, value, token.type());
         case "ifonline" -> Bukkit.getPlayer(value) != null;
         case "ifoffline" -> Bukkit.getPlayer(value) == null;
         case "ifempty" -> checkInventoryEmpty(player, value);
         case "ifinworld" -> checkWorld(player, value, false);
         case "ifingamemode" -> player != null && player.getGameMode().name().equalsIgnoreCase(value);
         case "ifhashealth" -> player != null && player.getHealth() >= parseDouble(value, 0);
         case "ifhashunger" -> player != null && player.getFoodLevel() >= parseInt(value, 0);
         case "ifhasair" -> player != null && player.getRemainingAir() >= parseInt(value, 0);
         case "check" -> evaluateCheck(value, sender, player, args);
         case "contains" -> evaluateContains(value, sender, player, args);
         case "cooldown" -> checkCooldown(playerCooldownKey(player, token.type() + ":" + value), parseDouble(value, 0));
         case "ucooldown" -> checkCooldown(sourceCooldownKey(player, token.type() + ":" + value), parseDouble(value, 0));
         case "gcooldown" -> checkCooldown("global:" + value, parseDouble(value, 0));
         case "votes" -> true;
         case "click" -> true;
         case "ptarget" -> {
            if (sender instanceof org.bukkit.command.ConsoleCommandSender console && player != null) {
               // ptarget is handled during variable replacement for console-driven aliases
               yield true;
            }
            yield false;
         }
         default -> true;
      };
   }

   private static boolean checkMoney(Player player, String value, boolean withdraw) {
      if (player == null) {
         return false;
      }
      Economy economy = DonutSMPCore.getInstance().getEconomy();
      if (economy == null) {
         return false;
      }
      double amount = parseDouble(value, -1);
      if (amount < 0) {
         return false;
      }
      if (economy.getBalance(player) < amount) {
         return false;
      }
      if (withdraw) {
         economy.withdrawPlayer(player, amount);
      }
      return true;
   }

   private static boolean checkExp(Player player, String value, boolean withdraw) {
      if (player == null) {
         return false;
      }
      int amount = parseInt(value, -1);
      if (amount < 0) {
         return false;
      }
      if (player.getTotalExperience() < amount) {
         return false;
      }
      if (withdraw) {
         player.setTotalExperience(player.getTotalExperience() - amount);
      }
      return true;
   }

   private static boolean checkItem(Player player, String type, String conditionType) {
      if (player == null) {
         return false;
      }
      ItemRequirement requirement = ItemRequirement.parse(type);
      if (requirement == null) {
         return false;
      }
      int found = countItems(player, requirement.material(), "exactitem".equals(conditionType) || "hasexactitem".equals(conditionType));
      if (found < requirement.amount()) {
         return false;
      }
      if ("item".equals(conditionType) || "exactitem".equals(conditionType)) {
         removeItems(player, requirement.material(), requirement.amount(), "exactitem".equals(conditionType));
      }
      return true;
   }

   private static int countItems(Player player, Material material, boolean exact) {
      int total = 0;
      for (ItemStack item : player.getInventory().getContents()) {
         if (item == null || item.getType().isAir()) {
            continue;
         }
         if (item.getType() != material) {
            continue;
         }
         if (exact && item.hasItemMeta()) {
            continue;
         }
         total += item.getAmount();
      }
      return total;
   }

   private static void removeItems(Player player, Material material, int amount, boolean exact) {
      int remaining = amount;
      ItemStack[] contents = player.getInventory().getContents();
      for (int slot = 0; slot < contents.length && remaining > 0; slot++) {
         ItemStack item = contents[slot];
         if (item == null || item.getType() != material) {
            continue;
         }
         if (exact && item.hasItemMeta()) {
            continue;
         }
         int remove = Math.min(item.getAmount(), remaining);
         item.setAmount(item.getAmount() - remove);
         if (item.getAmount() <= 0) {
            player.getInventory().setItem(slot, null);
         }
         remaining -= remove;
      }
   }

   private static boolean checkInventoryEmpty(Player player, String value) {
      if (player == null) {
         return false;
      }
      PlayerInventory inventory = player.getInventory();
      return switch (value.toLowerCase(Locale.ROOT)) {
         case "hand" -> isEmpty(inventory.getItemInMainHand());
         case "offhand" -> isEmpty(inventory.getItemInOffHand());
         case "armor" -> isEmpty(inventory.getHelmet()) && isEmpty(inventory.getChestplate())
            && isEmpty(inventory.getLeggings()) && isEmpty(inventory.getBoots());
         case "inv" -> inventoryContentsEmpty(inventory.getContents());
         case "ender" -> player != null && inventoryContentsEmpty(player.getEnderChest().getContents());
         default -> {
            if (value.startsWith("maininv-")) {
               yield countEmptyMainSlots(inventory) >= parseInt(value.substring("maininv-".length()), Integer.MAX_VALUE);
            }
            if (value.startsWith("quickbar-")) {
               yield countEmptyHotbarSlots(inventory) >= parseInt(value.substring("quickbar-".length()), Integer.MAX_VALUE);
            }
            if (value.startsWith("subinv-")) {
               yield countEmptySubSlots(inventory) >= parseInt(value.substring("subinv-".length()), Integer.MAX_VALUE);
            }
            yield false;
         }
      };
   }

   private static boolean checkWorld(Player player, String value, boolean inverted) {
      if (player == null) {
         return false;
      }
      String[] worlds = value.split("\\|");
      for (String world : worlds) {
         if (player.getWorld().getName().equalsIgnoreCase(world)) {
            return !inverted;
         }
      }
      return inverted;
   }

   private static boolean evaluateCheck(String value, CommandSender sender, Player player, String[] args) {
      Matcher matcher = Pattern.compile("(.+?)(==|>=|<=|!=|>|<|\\?=)(.+)").matcher(value);
      if (!matcher.matches()) {
         return false;
      }
      String left = AliasVariableReplacer.replace(matcher.group(1), sender, args);
      String operator = matcher.group(2);
      String right = AliasVariableReplacer.replace(matcher.group(3), sender, args);
      if ("null".equalsIgnoreCase(right) || "[empty]".equalsIgnoreCase(right)) {
         right = "";
      }

      if ("==".equals(operator) || "!=".equals(operator)) {
         boolean match = equalsAny(left, right);
         return "!=".equals(operator) ? !match : match;
      }

      double leftNumber = parseDouble(left, Double.NaN);
      double rightNumber = parseDouble(right, Double.NaN);
      if (Double.isNaN(leftNumber) || Double.isNaN(rightNumber)) {
         return false;
      }
      return switch (operator) {
         case ">" -> leftNumber > rightNumber;
         case ">=" -> leftNumber >= rightNumber;
         case "<" -> leftNumber < rightNumber;
         case "<=" -> leftNumber <= rightNumber;
         default -> false;
      };
   }

   private static boolean evaluateContains(String value, CommandSender sender, Player player, String[] args) {
      int separator = value.indexOf("=>");
      if (separator < 0) {
         return false;
      }
      String left = AliasVariableReplacer.replace(value.substring(0, separator), sender, args);
      String right = AliasVariableReplacer.replace(value.substring(separator + 2), sender, args);
      return left.contains(right);
   }

   private static boolean equalsAny(String left, String right) {
      if (left.equalsIgnoreCase(right)) {
         return true;
      }
      for (String option : right.split("\\|")) {
         if (left.equalsIgnoreCase(option.trim())) {
            return true;
         }
      }
      return false;
   }

   private static boolean checkCooldown(String key, double seconds) {
      if (seconds <= 0) {
         return true;
      }
      long now = System.currentTimeMillis();
      Long last = playerCooldowns.get(key);
      if (last != null && now - last < seconds * 1000L) {
         return false;
      }
      playerCooldowns.put(key, now);
      return true;
   }

   private static String playerCooldownKey(Player player, String value) {
      return (player == null ? "console" : player.getUniqueId().toString()) + ":" + value;
   }

   private static String sourceCooldownKey(Player player, String value) {
      return playerCooldownKey(player, value);
   }

   private static ActionType detectActionType(String token) {
      String type = token.endsWith("!") ? token.substring(0, token.length() - 1).toLowerCase(Locale.ROOT) : token.toLowerCase(Locale.ROOT);
      return switch (type) {
         case "msg" -> ActionType.MSG;
         case "broadcast" -> ActionType.BROADCAST;
         case "actionbar" -> ActionType.ACTIONBAR;
         case "title" -> ActionType.TITLE;
         case "subtitle" -> ActionType.SUBTITLE;
         case "kickall" -> ActionType.KICKALL;
         case "allplayers" -> ActionType.ALL_PLAYERS;
         case "closeinv" -> ActionType.CLOSE_INV;
         case "asconsole" -> ActionType.AS_CONSOLE;
         case "asplayer" -> ActionType.AS_PLAYER;
         case "asfakeop" -> ActionType.AS_FAKE_OP;
         case "ph" -> ActionType.RAW_PLACEHOLDERS;
         case "ch" -> ActionType.RAW_COLORS;
         default -> ActionType.DEFAULT;
      };
   }

   private static boolean isConditionType(String type) {
      return switch (type) {
         case "perm", "bperm", "moneycost", "hasmoney", "expcost", "hasexp", "item", "exactitem", "hasitem", "hasexactitem",
            "ifonline", "ifoffline", "ifempty", "ifinworld", "ifingamemode", "ifhashealth", "ifhashunger", "ifhasair",
            "check", "contains", "cooldown", "ucooldown", "gcooldown", "votes", "click", "ptarget", "if" -> true;
         default -> false;
      };
   }

   private static void sendConditionFailure(CommandSender sender, ConditionToken token) {
      sender.sendMessage(LegacyColors.color("#FF5555You do not meet the requirements for that command."));
   }

   private static String parseTargetAndMessage(String commandText, ExecutionContext context) {
      String trimmed = stripLeadingBang(commandText);
      int space = trimmed.indexOf(' ');
      if (space < 0) {
         return trimmed;
      }
      String targetName = trimmed.substring(0, space);
      String message = trimmed.substring(space + 1);
      Player target = Bukkit.getPlayer(targetName);
      if (target != null) {
         target.sendMessage(LegacyColors.color(message.startsWith("!") ? message.substring(1) : message));
      }
      return trimmed;
   }

   private static void sendMessage(String commandText, ExecutionContext context) {
      parseTargetAndMessage(commandText, context);
   }

   private static void sendActionBar(ExecutionContext context, String message) {
      if (context.contextPlayer() != null) {
         context.contextPlayer().sendActionBar(message);
      }
   }

   private static void sendTitle(ExecutionContext context, String title, String subtitle) {
      if (context.contextPlayer() != null) {
         context.contextPlayer().sendTitle(title == null ? "" : title, subtitle == null ? "" : subtitle, 10, 40, 10);
      }
   }

   private static void scheduleDelayed(
      CommandSender sender,
      Player contextPlayer,
      String[] args,
      String aliasName,
      String sourceId,
      List<String> remaining,
      double seconds,
      String delayName
   ) {
      long ticks = Math.max(1L, Math.round(seconds * 20.0D));
      DelayScheduler.schedule(delayName, () -> executeLines(remaining, sender, contextPlayer, args, aliasName, sourceId));
      oOKoOoOK.getInstance().runLater(() -> DelayScheduler.run(delayName), ticks);
   }

   private static String stripLeadingBang(String value) {
      return value.startsWith("!") ? value.substring(1) : value;
   }

   private static boolean isEmpty(ItemStack item) {
      return item == null || item.getType().isAir();
   }

   private static boolean inventoryContentsEmpty(ItemStack[] contents) {
      for (ItemStack item : contents) {
         if (!isEmpty(item)) {
            return false;
         }
      }
      return true;
   }

   private static int countEmptyMainSlots(PlayerInventory inventory) {
      int empty = 0;
      for (int slot = 9; slot <= 35; slot++) {
         if (isEmpty(inventory.getItem(slot))) {
            empty++;
         }
      }
      return empty;
   }

   private static int countEmptyHotbarSlots(PlayerInventory inventory) {
      int empty = 0;
      for (int slot = 0; slot <= 8; slot++) {
         if (isEmpty(inventory.getItem(slot))) {
            empty++;
         }
      }
      return empty;
   }

   private static int countEmptySubSlots(PlayerInventory inventory) {
      int empty = 0;
      for (int slot = 9; slot <= 35; slot++) {
         if (isEmpty(inventory.getItem(slot))) {
            empty++;
         }
      }
      return Math.min(empty, 27);
   }

   private static double parseDouble(String value, double fallback) {
      try {
         return Double.parseDouble(value);
      } catch (NumberFormatException ex) {
         return fallback;
      }
   }

   private static int parseInt(String value, int fallback) {
      try {
         return Integer.parseInt(value);
      } catch (NumberFormatException ex) {
         return fallback;
      }
   }

   public record ExecutionResult(boolean executed, boolean stopped) {
   }

   private enum LineType {
      COMMAND,
      IF_STATEMENT,
      DELAY,
      STOP_DELAY
   }

   private enum ActionType {
      DEFAULT,
      MSG,
      BROADCAST,
      ACTIONBAR,
      TITLE,
      SUBTITLE,
      KICKALL,
      ALL_PLAYERS,
      CLOSE_INV,
      AS_CONSOLE,
      AS_PLAYER,
      AS_FAKE_OP,
      RAW_PLACEHOLDERS,
      RAW_COLORS
   }

   private record ConditionToken(
      String type,
      String value,
      boolean inverted,
      boolean notifyFailure,
      boolean cancelRemaining,
      boolean stopOnMatch
   ) {
   }

   private record ParsedLine(
      LineType type,
      String conditionText,
      String actionPrefix,
      double delaySeconds,
      String delayName,
      String commandText,
      String statementName,
      boolean inverted,
      boolean stopOnMatch,
      boolean cancelRemaining,
      boolean notifyFailure,
      ActionType actionType,
      String remainder
   ) {
   }

   private record ExecutionContext(
      CommandSender sender,
      Player contextPlayer,
      String[] args,
      String aliasName,
      String sourceId,
      Map<String, Boolean> statements
   ) {
      CommandSender effectiveSender() {
         return this.sender;
      }

      ExecutionContext withSender(CommandSender sender) {
         return new ExecutionContext(sender, this.contextPlayer, this.args, this.aliasName, this.sourceId, this.statements);
      }

      ExecutionContext withConsoleSender() {
         return new ExecutionContext(Bukkit.getConsoleSender(), this.contextPlayer, this.args, this.aliasName, this.sourceId, this.statements);
      }
   }

   private record ItemRequirement(Material material, int amount) {
      static ItemRequirement parse(String value) {
         try {
            String[] parts = value.split(";");
            Material material = Material.matchMaterial(parts[0].toUpperCase(Locale.ROOT));
            if (material == null) {
               return null;
            }
            int amount = parts.length > 1 ? Integer.parseInt(parts[1]) : 1;
            return new ItemRequirement(material, amount);
         } catch (NumberFormatException ex) {
            return null;
         }
      }
   }

   private static final class DelayScheduler {
      private static final Map<String, Runnable> tasks = new ConcurrentHashMap<>();

      private DelayScheduler() {
      }

      static void schedule(String name, Runnable task) {
         if (name == null || name.isBlank()) {
            return;
         }
         tasks.put(name.toLowerCase(Locale.ROOT), task);
      }

      static void run(String name) {
         if (name == null || name.isBlank()) {
            return;
         }
         Runnable task = tasks.remove(name.toLowerCase(Locale.ROOT));
         if (task != null) {
            task.run();
         }
      }

      static void cancel(String name) {
         if (name == null || name.isBlank()) {
            return;
         }
         tasks.remove(name.toLowerCase(Locale.ROOT));
      }
   }
}
