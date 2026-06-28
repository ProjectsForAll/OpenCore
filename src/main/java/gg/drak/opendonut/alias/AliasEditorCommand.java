package gg.drak.opendonut.alias;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class AliasEditorCommand implements CommandExecutor, TabCompleter {
   private static final String PERMISSION = "donutalias.admin";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission(PERMISSION)) {
         sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to use this command."));
         return true;
      }

      AliasManager manager = AliasManager.getInstance();
      if (manager == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Alias manager is not available."));
         return true;
      }

      if (args.length == 0) {
         return openList(sender, 1);
      }

      if (args.length == 1) {
         Integer page = tryParsePage(args[0]);
         if (page != null) {
            return openList(sender, page);
         }
         if ("add".equalsIgnoreCase(args[0])) {
            return beginAddAlias(sender);
         }
         if ("reload".equalsIgnoreCase(args[0])) {
            manager.reloadFromDatabase();
            sender.sendMessage(LegacyColors.color("#00FC88Reloaded custom aliases from the database."));
            return true;
         }
         if ("list".equalsIgnoreCase(args[0])) {
            sendTextList(sender, manager);
            return true;
         }
         CustomAlias alias = AliasEditorChatGui.resolveAlias(args[0]);
         if (alias != null && sender instanceof Player player) {
            AliasEditorChatGui.openCommands(player, alias);
            return true;
         }
      }

      if (args.length >= 1 && "add".equalsIgnoreCase(args[0])) {
         return createAlias(sender, manager, joinArgs(args, 1));
      }

      if (args.length >= 2 && "new".equalsIgnoreCase(args[0])
         && !"commands".equalsIgnoreCase(args[1])
         && !"remove".equalsIgnoreCase(args[1])) {
         return handleQuickNew(sender, manager, joinArgs(args, 1));
      }

      CustomAlias alias = args.length > 0 ? AliasEditorChatGui.resolveAlias(args[0]) : null;
      if (alias == null) {
         sendUsage(sender);
         return true;
      }

      String token = AliasEditorMessages.aliasCommandToken(alias.name());
      if (args.length == 1) {
         if (sender instanceof Player player) {
            AliasEditorChatGui.openCommands(player, alias);
         }
         return true;
      }

      return switch (args[1].toLowerCase(Locale.ROOT)) {
         case "commands" -> {
            if (sender instanceof Player player) {
               AliasEditorChatGui.openCommands(player, alias);
            }
            yield true;
         }
         case "customtab" -> handleCustomTab(sender, manager, alias, token, args);
         case "file" -> {
            if (sender instanceof Player player) {
               player.sendMessage(LegacyColors.color("#AAAAAACurrent destination: database"));
               AliasEditorChatGui.openCommands(player, alias);
            } else {
               sender.sendMessage(LegacyColors.color("Located at: database"));
            }
            yield true;
         }
         case "add" -> {
            if (args.length >= 3) {
               yield appendCommand(sender, manager, alias, joinArgs(args, 2));
            }
            if (sender instanceof Player player) {
               AliasEditorChatGui.promptAddCommand(player, alias);
            }
            yield true;
         }
         case "remove" -> {
            manager.deleteAlias(alias.name());
            yield openList(sender, 1);
         }
         case "confirmdelete" -> {
            if (sender instanceof Player player) {
               AliasEditorChatGui.confirmDeleteAlias(player, alias);
            }
            yield true;
         }
         case "toggle" -> handleToggle(sender, manager, alias, args);
         case "deleteline" -> {
            if (args.length >= 3 && sender instanceof Player player) {
               AliasEditorChatGui.confirmDeleteLine(player, alias, parseIndex(args[2]));
            }
            yield true;
         }
         case "removeline" -> removeCommandLine(sender, manager, alias, args);
         case "moveup" -> moveCommandLine(sender, manager, alias, args, -1);
         case "movedown" -> moveCommandLine(sender, manager, alias, args, 1);
         case "editline" -> {
            if (sender instanceof Player player && args.length >= 3) {
               int index = parseIndex(args[2]);
               List<String> commands = alias.editableCommands();
               if (index >= 0 && index < commands.size()) {
                  AliasEditorChatGui.promptEditCommand(player, alias, index, commands.get(index));
               }
            }
            yield true;
         }
         case "setline" -> setCommandLine(sender, manager, alias, args);
         default -> {
            sendUsage(sender);
            yield true;
         }
      };
   }

   private boolean handleCustomTab(CommandSender sender, AliasManager manager, CustomAlias alias, String token, String[] args) {
      if (args.length >= 3) {
         return switch (args[2].toLowerCase(Locale.ROOT)) {
            case "add" -> {
               if (args.length >= 4) {
                  List<String> tabs = new ArrayList<>(alias.tabCompletes());
                  tabs.add(joinArgs(args, 3));
                  saveCustomTab(sender, manager, alias.toBuilder().tabCompletes(tabs).build());
                  yield true;
               }
               if (sender instanceof Player player) {
                  String prefix = AliasEditorMessages.commandRoot() + " " + token + " customtab add ";
                  if (!AliasEditorChatInput.getInstance().begin(player, prefix, message ->
                     player.performCommand("aliaseditor " + token + " customtab add " + message))) {
                     yield true;
                  }
                  player.sendMessage(AliasEditorMessages.addInfo());
               }
               yield true;
            }
            case "deleteline" -> {
               if (sender instanceof Player player && args.length >= 4) {
                  AliasEditorChatGui.confirmDeleteTabLine(player, alias, parseIndex(args[3]));
               }
               yield true;
            }
            case "removeline" -> {
               if (args.length >= 4) {
                  int index = parseIndex(args[3]);
                  List<String> tabs = new ArrayList<>(alias.tabCompletes());
                  if (index >= 0 && index < tabs.size()) {
                     tabs.remove(index);
                     saveCustomTab(sender, manager, alias.toBuilder().tabCompletes(tabs).build());
                  }
               }
               yield true;
            }
            default -> true;
         };
      }
      if (sender instanceof Player player) {
         AliasEditorChatGui.openCustomTab(player, alias);
      }
      return true;
   }

   private boolean handleToggle(CommandSender sender, AliasManager manager, CustomAlias alias, String[] args) {
      if (args.length < 3) {
         return true;
      }
      CustomAlias.Builder builder = alias.toBuilder();
      switch (args[2].toLowerCase(Locale.ROOT)) {
         case "perm" -> builder.requiresPerm(!alias.requiresPerm());
         case "tab" -> builder.tabComplete(!alias.tabComplete());
         case "addtab" -> builder.addTab(!alias.addTab());
         case "exact" -> builder.exact(!alias.exact());
         default -> {
            return true;
         }
      }
      saveAlias(sender, manager, builder.build());
      return true;
   }

   private boolean handleQuickNew(CommandSender sender, AliasManager manager, String joined) {
      if (!joined.contains("-")) {
         return false;
      }
      int dash = joined.indexOf('-');
      String aliasName = joined.substring(0, dash).trim();
      String commandLine = joined.substring(dash + 1).trim();
      if (aliasName.isBlank() || commandLine.isBlank()) {
         return false;
      }
      CustomAlias alias = CustomAlias.builder(aliasName.toLowerCase(Locale.ROOT))
         .branches(CustomAlias.defaultBranch(List.of(commandLine)))
         .build();
      manager.saveAlias(alias);
      if (sender instanceof Player player) {
         AliasEditorChatGui.openCommands(player, alias);
      }
      return true;
   }

   private boolean createAlias(CommandSender sender, AliasManager manager, String aliasName) {
      if (aliasName.isBlank()) {
         sender.sendMessage(LegacyColors.color("#FF5555Could not parse alias name."));
         return true;
      }
      CustomAlias alias = CustomAlias.builder(aliasName.toLowerCase(Locale.ROOT)).build();
      manager.saveAlias(alias);
      if (sender instanceof Player player) {
         AliasEditorChatGui.openCommands(player, alias);
      }
      return true;
   }

   private boolean beginAddAlias(CommandSender sender) {
      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555This editor requires a player."));
         return true;
      }
      AliasEditorChatGui.promptNewAlias(player);
      return true;
   }

   private boolean appendCommand(CommandSender sender, AliasManager manager, CustomAlias alias, String commandLine) {
      List<String> commands = new ArrayList<>(alias.editableCommands());
      commands.add(commandLine);
      saveAlias(sender, manager, alias.withEditableCommands(commands));
      return true;
   }

   private boolean setCommandLine(CommandSender sender, AliasManager manager, CustomAlias alias, String[] args) {
      if (args.length < 4) {
         return true;
      }
      int index = parseIndex(args[2]);
      String commandLine = joinArgs(args, 3);
      List<String> commands = new ArrayList<>(alias.editableCommands());
      while (commands.size() <= index) {
         commands.add("");
      }
      commands.set(index, commandLine);
      saveAlias(sender, manager, alias.withEditableCommands(commands));
      return true;
   }

   private boolean removeCommandLine(CommandSender sender, AliasManager manager, CustomAlias alias, String[] args) {
      if (args.length < 3) {
         return true;
      }
      int index = parseIndex(args[2]);
      List<String> commands = new ArrayList<>(alias.editableCommands());
      if (index >= 0 && index < commands.size()) {
         commands.remove(index);
         saveAlias(sender, manager, alias.withEditableCommands(commands));
      }
      return true;
   }

   private boolean moveCommandLine(CommandSender sender, AliasManager manager, CustomAlias alias, String[] args, int direction) {
      if (args.length < 3) {
         return true;
      }
      int from = parseIndex(args[2]);
      int to = from + direction;
      List<String> commands = new ArrayList<>(alias.editableCommands());
      if (from < 0 || from >= commands.size() || to < 0 || to >= commands.size()) {
         if (sender instanceof Player player) {
            AliasEditorChatGui.openCommands(player, alias);
         }
         return true;
      }
      String temp = commands.get(from);
      commands.set(from, commands.get(to));
      commands.set(to, temp);
      saveAlias(sender, manager, alias.withEditableCommands(commands));
      return true;
   }

   private void saveAlias(CommandSender sender, AliasManager manager, CustomAlias alias) {
      manager.saveAlias(alias);
      if (sender instanceof Player player) {
         CustomAlias refreshed = manager.getAlias(alias.name());
         if (refreshed != null) {
            AliasEditorChatGui.openCommands(player, refreshed);
         }
      }
   }

   private void saveCustomTab(CommandSender sender, AliasManager manager, CustomAlias alias) {
      manager.saveAlias(alias);
      if (sender instanceof Player player) {
         CustomAlias refreshed = manager.getAlias(alias.name());
         if (refreshed != null) {
            AliasEditorChatGui.openCustomTab(player, refreshed);
         }
      }
   }

   private boolean openList(CommandSender sender, int page) {
      if (sender instanceof Player player) {
         AliasEditorChatGui.openList(player, page);
         return true;
      }
      AliasManager manager = AliasManager.getInstance();
      if (manager != null) {
         sendTextList(sender, manager);
      }
      return true;
   }

   private static Integer tryParsePage(String value) {
      try {
         return Integer.parseInt(value);
      } catch (NumberFormatException exception) {
         return null;
      }
   }

   private static int parseIndex(String value) {
      try {
         return Integer.parseInt(value);
      } catch (NumberFormatException exception) {
         return -1;
      }
   }

   private static String joinArgs(String[] args, int start) {
      if (start >= args.length) {
         return "";
      }
      return String.join(" ", Arrays.copyOfRange(args, start, args.length)).trim();
   }

   private static void sendTextList(CommandSender sender, AliasManager manager) {
      if (manager.getAliases().isEmpty()) {
         sender.sendMessage(LegacyColors.color("#AAAAAANo custom aliases configured."));
         return;
      }
      sender.sendMessage(LegacyColors.color("#38C1FCCustom Aliases:"));
      for (CustomAlias alias : manager.getAliases().values()) {
         sender.sendMessage(LegacyColors.color("#00FC88- /" + alias.name() + " #AAAAAA(" + alias.branches().size() + " branches)"));
      }
   }

   private static void sendUsage(CommandSender sender) {
      sender.sendMessage(LegacyColors.color("#FF5555Usage: /aliaseditor [page|add|new|reload|list|<alias> [commands|customtab|add|remove|toggle ...]]"));
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.hasPermission(PERMISSION)) {
         return Collections.emptyList();
      }
      AliasManager manager = AliasManager.getInstance();
      if (manager == null) {
         return Collections.emptyList();
      }

      if (args.length == 1) {
         List<String> options = new ArrayList<>(List.of("add", "new", "reload", "list", "1", "2", "3"));
         options.addAll(manager.getAliases().keySet().stream().map(AliasEditorMessages::encodeAlias).toList());
         return filter(options, args[0]);
      }

      if (args.length == 2) {
         List<String> options = new ArrayList<>(List.of("commands", "customtab", "file", "add", "remove", "toggle"));
         options.addAll(manager.getAliases().keySet());
         return filter(options, args[1]);
      }

      if (args.length == 3 && "toggle".equalsIgnoreCase(args[1])) {
         return filter(List.of("perm", "tab", "addtab", "exact"), args[2]);
      }

      return Collections.emptyList();
   }

   private static List<String> filter(List<String> options, String prefix) {
      String lower = prefix.toLowerCase(Locale.ROOT);
      return options.stream().filter(value -> value.toLowerCase(Locale.ROOT).startsWith(lower)).sorted().toList();
   }
}
