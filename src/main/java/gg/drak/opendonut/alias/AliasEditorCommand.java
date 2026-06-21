package gg.drak.opendonut.alias;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import skido.KoOKKo0K;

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
         if (sender instanceof Player player) {
            new AliasEditorGui(player).openList();
         } else {
            sendList(sender, manager);
         }
         return true;
      }

      String sub = args[0].toLowerCase(Locale.ROOT);
      return switch (sub) {
         case "new" -> handleNew(sender, manager, args);
         case "remove", "delete" -> handleRemove(sender, manager, args);
         case "reload" -> {
            manager.reloadFromDatabase();
            sender.sendMessage(LegacyColors.color("#00FC88Reloaded custom aliases from the database."));
            yield true;
         }
         case "list" -> {
            sendList(sender, manager);
            yield true;
         }
         case "addcmd" -> handleAddCommand(sender, manager, args);
         case "setperm" -> handleSetPermission(sender, manager, args);
         case "settab" -> handleSetTab(sender, manager, args);
         default -> {
            if (sender instanceof Player player) {
               CustomAlias alias = manager.getAlias(sub);
               if (alias != null) {
                  new AliasEditorGui(player, alias).openCommands();
                  yield true;
               }
            }
            sendUsage(sender);
            yield true;
         }
      };
   }

   private boolean handleNew(CommandSender sender, AliasManager manager, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /aliaseditor new <alias>-<command...> or /aliaseditor new <alias> <branch>-<command...>"));
         return true;
      }

      ParsedNewAlias parsed = parseNewAlias(args);
      if (parsed == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Could not parse alias. Example: /aliaseditor new h-heal [playerName] $1-"));
         return true;
      }

      CustomAlias existing = manager.getAlias(parsed.aliasName());
      List<CustomAlias.Branch> branches = existing == null
         ? new ArrayList<>()
         : new ArrayList<>(existing.branches());

      boolean replaced = false;
      for (int i = 0; i < branches.size(); i++) {
         CustomAlias.Branch branch = branches.get(i);
         if (matchesBranchKey(branch.matchKey(), parsed.branchKey())) {
            List<String> commands = new ArrayList<>(branch.commands());
            commands.add(parsed.commandLine());
            branches.set(i, new CustomAlias.Branch(branch.matchKey(), commands));
            replaced = true;
            break;
         }
      }
      if (!replaced) {
         branches.add(new CustomAlias.Branch(parsed.branchKey(), List.of(parsed.commandLine())));
      }

      CustomAlias alias = CustomAlias.builder(parsed.aliasName())
         .permission(existing == null ? null : existing.permission())
         .tabCompletes(existing == null ? List.of() : existing.tabCompletes())
         .addTab(existing != null && existing.addTab())
         .branches(branches)
         .build();

      if (manager.saveAlias(alias)) {
         sender.sendMessage(LegacyColors.color("#00FC88Saved alias #38C1FC/" + parsed.aliasName() + "#00FC88."));
      } else {
         sender.sendMessage(LegacyColors.color("#FF5555Failed to save alias."));
      }
      return true;
   }

   private boolean handleRemove(CommandSender sender, AliasManager manager, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /aliaseditor remove <alias>"));
         return true;
      }
      if (manager.deleteAlias(args[1])) {
         sender.sendMessage(LegacyColors.color("#00FC88Removed alias #38C1FC/" + args[1].toLowerCase(Locale.ROOT) + "#00FC88."));
      } else {
         sender.sendMessage(LegacyColors.color("#FF5555Alias not found."));
      }
      return true;
   }

   private boolean handleAddCommand(CommandSender sender, AliasManager manager, String[] args) {
      if (args.length < 3) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /aliaseditor addcmd <alias> <command line>"));
         return true;
      }
      String aliasName = args[1].toLowerCase(Locale.ROOT);
      CustomAlias existing = manager.getAlias(aliasName);
      if (existing == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Alias not found."));
         return true;
      }

      String commandLine = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
      List<CustomAlias.Branch> branches = new ArrayList<>(existing.branches());
      if (branches.isEmpty()) {
         branches.add(new CustomAlias.Branch("", List.of(commandLine)));
      } else {
         CustomAlias.Branch first = branches.get(0);
         List<String> commands = new ArrayList<>(first.commands());
         commands.add(commandLine);
         branches.set(0, new CustomAlias.Branch(first.matchKey(), commands));
      }

      CustomAlias updated = CustomAlias.builder(aliasName)
         .permission(existing.permission())
         .tabCompletes(existing.tabCompletes())
         .addTab(existing.addTab())
         .branches(branches)
         .build();
      manager.saveAlias(updated);
      sender.sendMessage(LegacyColors.color("#00FC88Added command to #38C1FC/" + aliasName + "#00FC88."));
      return true;
   }

   private boolean handleSetPermission(CommandSender sender, AliasManager manager, String[] args) {
      if (args.length < 3) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /aliaseditor setperm <alias> <permission|none>"));
         return true;
      }
      CustomAlias existing = manager.getAlias(args[1]);
      if (existing == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Alias not found."));
         return true;
      }
      String permission = "none".equalsIgnoreCase(args[2]) ? null : args[2];
      CustomAlias updated = CustomAlias.builder(existing.name())
         .permission(permission)
         .tabCompletes(existing.tabCompletes())
         .addTab(existing.addTab())
         .branches(existing.branches())
         .build();
      manager.saveAlias(updated);
      sender.sendMessage(LegacyColors.color("#00FC88Updated permission for #38C1FC/" + existing.name() + "#00FC88."));
      return true;
   }

   private boolean handleSetTab(CommandSender sender, AliasManager manager, String[] args) {
      if (args.length < 3) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /aliaseditor settab <alias> <tab line>"));
         return true;
      }
      CustomAlias existing = manager.getAlias(args[1]);
      if (existing == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Alias not found."));
         return true;
      }
      String tabLine = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
      List<String> tabs = new ArrayList<>(existing.tabCompletes());
      tabs.add(tabLine);
      CustomAlias updated = CustomAlias.builder(existing.name())
         .permission(existing.permission())
         .tabCompletes(tabs)
         .addTab(existing.addTab())
         .branches(existing.branches())
         .build();
      manager.saveAlias(updated);
      sender.sendMessage(LegacyColors.color("#00FC88Added custom tab complete line."));
      return true;
   }

   private static ParsedNewAlias parseNewAlias(String[] args) {
      String joined = String.join(" ", Arrays.copyOfRange(args, 1, args.length)).trim();
      int dash = joined.indexOf('-');
      if (dash <= 0) {
         return null;
      }

      String aliasPart = joined.substring(0, dash).trim();
      String remainder = joined.substring(dash + 1).trim();
      if (remainder.isEmpty()) {
         return null;
      }

      String aliasName;
      String branchKey = "";
      String commandLine;

      int space = aliasPart.lastIndexOf(' ');
      if (space > 0) {
         aliasName = aliasPart.substring(0, space).trim().toLowerCase(Locale.ROOT);
         branchKey = aliasPart.substring(space + 1).trim();
      } else {
         aliasName = aliasPart.toLowerCase(Locale.ROOT);
      }

      commandLine = remainder;
      if (aliasName.isBlank()) {
         return null;
      }
      return new ParsedNewAlias(aliasName, branchKey, commandLine);
   }

   private static boolean matchesBranchKey(String existing, String requested) {
      String left = existing == null ? "" : existing;
      String right = requested == null ? "" : requested;
      return left.equalsIgnoreCase(right);
   }

   private static void sendList(CommandSender sender, AliasManager manager) {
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
      sender.sendMessage(LegacyColors.color("#FF5555Usage: /aliaseditor [list|new|remove|reload|addcmd|setperm|settab|<alias>]"));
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
         List<String> options = new ArrayList<>(List.of("new", "remove", "reload", "list", "addcmd", "setperm", "settab"));
         options.addAll(manager.getAliases().keySet());
         return filter(options, args[0]);
      }

      if (args.length == 2 && List.of("remove", "delete", "addcmd", "setperm", "settab").contains(args[0].toLowerCase(Locale.ROOT))) {
         return filter(new ArrayList<>(manager.getAliases().keySet()), args[1]);
      }

      return Collections.emptyList();
   }

   private static List<String> filter(List<String> options, String prefix) {
      String lower = prefix.toLowerCase(Locale.ROOT);
      return options.stream().filter(value -> value.toLowerCase(Locale.ROOT).startsWith(lower)).sorted().toList();
   }

   private record ParsedNewAlias(String aliasName, String branchKey, String commandLine) {
   }
}
