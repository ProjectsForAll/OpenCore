package gg.drak.opendonut.tags;

import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import gg.drak.opendonut.util.PlayerTabCompletion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import gg.drak.opendonut.util.ChatText;
public final class TagCommand implements CommandExecutor, TabCompleter {
   private static final String ADMIN_PERMISSION = "donuttags.admin";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission(ADMIN_PERMISSION)) {
         sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to use this command."));
         return true;
      }

      if (args.length == 0) {
         this.sendUsage(sender);
         return true;
      }

      String sub = args[0].toLowerCase(Locale.ROOT);
      return switch (sub) {
         case "create" -> this.handleCreate(sender, args);
         case "set" -> this.handleSet(sender, args);
         case "remove" -> this.handleRemove(sender, args);
         case "grant" -> this.handleGrant(sender, args);
         case "group" -> this.handleGroup(sender, args);
         default -> {
            this.sendUsage(sender);
            yield true;
         }
      };
   }

   private boolean handleCreate(CommandSender sender, String[] args) {
      if (args.length < 3) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /tag create <tag-id> \"<tag display>\""));
         return true;
      }

      String tagId = args[1].toLowerCase(Locale.ROOT);
      if (!tagId.matches("[a-z0-9_-]+")) {
         sender.sendMessage(LegacyColors.color("#FF5555Tag id must use lowercase letters, numbers, underscores, or hyphens."));
         return true;
      }

      String display = parseQuotedDisplay(args, 2);
      if (display.isEmpty()) {
         sender.sendMessage(LegacyColors.color("#FF5555Tag display cannot be empty."));
         return true;
      }

      TagManager manager = TagManager.getInstance();
      if (manager.tagExists(tagId)) {
         sender.sendMessage(LegacyColors.color("#FF5555A tag with that id already exists."));
         return true;
      }

      if (manager.createTag(tagId, display)) {
         sender.sendMessage(LegacyColors.color("#00FC88Created tag &f" + tagId + " #00FC88with display " + LegacyColors.color(display)));
      } else {
         sender.sendMessage(LegacyColors.color("#FF5555Failed to create tag."));
      }
      return true;
   }

   private boolean handleSet(CommandSender sender, String[] args) {
      if (args.length < 3) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /tag set <tag-id> \"<tag display>\""));
         return true;
      }

      String tagId = args[1].toLowerCase(Locale.ROOT);
      String display = parseQuotedDisplay(args, 2);
      if (display.isEmpty()) {
         sender.sendMessage(LegacyColors.color("#FF5555Tag display cannot be empty."));
         return true;
      }

      TagManager manager = TagManager.getInstance();
      if (!manager.tagExists(tagId)) {
         sender.sendMessage(LegacyColors.color("#FF5555Unknown tag id."));
         return true;
      }

      if (manager.setTagDisplay(tagId, display)) {
         sender.sendMessage(LegacyColors.color("#00FC88Updated tag &f" + tagId + " #00FC88display to " + LegacyColors.color(display)));
      } else {
         sender.sendMessage(LegacyColors.color("#FF5555Failed to update tag."));
      }
      return true;
   }

   private boolean handleRemove(CommandSender sender, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /tag remove <tag-id>"));
         return true;
      }

      String tagId = args[1].toLowerCase(Locale.ROOT);
      TagManager manager = TagManager.getInstance();
      if (!manager.tagExists(tagId)) {
         sender.sendMessage(LegacyColors.color("#FF5555Unknown tag id."));
         return true;
      }

      if (manager.removeTag(tagId)) {
         sender.sendMessage(LegacyColors.color("#00FC88Removed tag &f" + tagId));
      } else {
         sender.sendMessage(LegacyColors.color("#FF5555Failed to remove tag."));
      }
      return true;
   }

   private boolean handleGrant(CommandSender sender, String[] args) {
      if (args.length < 3) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /tag grant <player> <tag-id>"));
         return true;
      }

      OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
      if (!target.hasPlayedBefore() && !target.isOnline()) {
         sender.sendMessage(LegacyColors.color("#FF5555Player not found."));
         return true;
      }

      String tagId = args[2].toLowerCase(Locale.ROOT);
      TagManager manager = TagManager.getInstance();
      if (!manager.tagExists(tagId)) {
         sender.sendMessage(LegacyColors.color("#FF5555Unknown tag id."));
         return true;
      }

      int result = manager.grantTag(target.getUniqueId(), tagId);
      if (result == 1) {
         sender.sendMessage(LegacyColors.color("#00FC88Granted tag &f" + tagId + " #00FC88to &f" + target.getName()));
         if (target.isOnline() && target.getPlayer() != null) {
            target.getPlayer().sendMessage(LegacyColors.color("#00FC88You received a new chat tag. Use &f/tags #00FC88to equip it."));
         }
      } else {
         sender.sendMessage(LegacyColors.color("#FFAA00That player already has that tag granted."));
      }
      return true;
   }

   private boolean handleGroup(CommandSender sender, String[] args) {
      if (args.length < 3) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /tag group <create|add|remove|grant> ..."));
         return true;
      }

      String action = args[1].toLowerCase(Locale.ROOT);
      TagManager manager = TagManager.getInstance();

      return switch (action) {
         case "create" -> {
            if (args.length < 3) {
               sender.sendMessage(LegacyColors.color("#FF5555Usage: /tag group create <tag-group-id>"));
               yield true;
            }
            String groupId = args[2].toLowerCase(Locale.ROOT);
            if (!groupId.matches("[a-z0-9_-]+")) {
               sender.sendMessage(LegacyColors.color("#FF5555Group id must use lowercase letters, numbers, underscores, or hyphens."));
               yield true;
            }
            if (manager.groupExists(groupId)) {
               sender.sendMessage(LegacyColors.color("#FF5555A group with that id already exists."));
               yield true;
            }
            if (manager.createGroup(groupId)) {
               sender.sendMessage(LegacyColors.color("#00FC88Created tag group &f" + groupId));
            } else {
               sender.sendMessage(LegacyColors.color("#FF5555Failed to create tag group."));
            }
            yield true;
         }
         case "add", "remove" -> {
            if (args.length < 4) {
               sender.sendMessage(LegacyColors.color("#FF5555Usage: /tag group " + action + " <tag-group-id> <tag-id>"));
               yield true;
            }
            String groupId = args[2].toLowerCase(Locale.ROOT);
            String tagId = args[3].toLowerCase(Locale.ROOT);
            if (!manager.groupExists(groupId)) {
               sender.sendMessage(LegacyColors.color("#FF5555Unknown tag group."));
               yield true;
            }
            if (!manager.tagExists(tagId)) {
               sender.sendMessage(LegacyColors.color("#FF5555Unknown tag id."));
               yield true;
            }
            boolean success = action.equals("add")
               ? manager.addTagToGroup(groupId, tagId)
               : manager.removeTagFromGroup(groupId, tagId);
            if (success) {
               sender.sendMessage(LegacyColors.color("#00FC88" + (action.equals("add") ? "Added" : "Removed") + " tag &f" + tagId + " #00FC88"
                  + (action.equals("add") ? "to" : "from") + " group &f" + groupId));
            } else {
               sender.sendMessage(LegacyColors.color("#FFAA00No change made (tag may already be " + (action.equals("add") ? "in" : "absent from") + " that group)."));
            }
            yield true;
         }
         case "grant" -> {
            if (args.length < 4) {
               sender.sendMessage(LegacyColors.color("#FF5555Usage: /tag group grant <player> <tag-group-id>"));
               yield true;
            }
            OfflinePlayer target = Bukkit.getOfflinePlayer(args[2]);
            if (!target.hasPlayedBefore() && !target.isOnline()) {
               sender.sendMessage(LegacyColors.color("#FF5555Player not found."));
               yield true;
            }
            String groupId = args[3].toLowerCase(Locale.ROOT);
            if (!manager.groupExists(groupId)) {
               sender.sendMessage(LegacyColors.color("#FF5555Unknown tag group."));
               yield true;
            }
            int granted = manager.grantGroup(target.getUniqueId(), groupId);
            if (granted == 0) {
               sender.sendMessage(LegacyColors.color("#FF5555Unknown tag group."));
            } else if (granted == -2) {
               sender.sendMessage(LegacyColors.color("#FFAA00That group has no tags to grant."));
            } else if (granted > 0) {
               sender.sendMessage(LegacyColors.color("#00FC88Granted &f" + granted + " #00FC88tag(s) from group &f" + groupId + " #00FC88to &f" + target.getName()));
               if (target.isOnline() && target.getPlayer() != null) {
                  target.getPlayer().sendMessage(LegacyColors.color("#00FC88You received new chat tags. Use &f/tags #00FC88to equip one."));
               }
            } else {
               sender.sendMessage(LegacyColors.color("#FFAA00That player already has all tags from that group."));
            }
            yield true;
         }
         default -> {
            this.sendUsage(sender);
            yield true;
         }
      };
   }

   static String parseQuotedDisplay(String[] args, int startIndex) {
      if (startIndex >= args.length) {
         return "";
      }

      String joined = String.join(" ", Arrays.copyOfRange(args, startIndex, args.length));
      if (joined.length() >= 2 && joined.startsWith("\"") && joined.endsWith("\"")) {
         return joined.substring(1, joined.length() - 1);
      }
      return joined;
   }

   private void sendUsage(CommandSender sender) {
      sender.sendMessage(LegacyColors.color("#FF5555Tag admin commands:"));
      sender.sendMessage(LegacyColors.color("#AAAAAA/tag create <tag-id> \"<tag display>\""));
      sender.sendMessage(LegacyColors.color("#AAAAAA/tag set <tag-id> \"<tag display>\""));
      sender.sendMessage(LegacyColors.color("#AAAAAA/tag remove <tag-id>"));
      sender.sendMessage(LegacyColors.color("#AAAAAA/tag grant <player> <tag-id>"));
      sender.sendMessage(LegacyColors.color("#AAAAAA/tag group create <tag-group-id>"));
      sender.sendMessage(LegacyColors.color("#AAAAAA/tag group add|remove <tag-group-id> <tag-id>"));
      sender.sendMessage(LegacyColors.color("#AAAAAA/tag group grant <player> <tag-group-id>"));
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.hasPermission(ADMIN_PERMISSION)) {
         return Collections.emptyList();
      }

      TagManager manager = TagManager.getInstance();
      if (manager == null) {
         return Collections.emptyList();
      }

      if (args.length == 1) {
         return filter(List.of("create", "set", "remove", "grant", "group"), args[0]);
      }

      String sub = args[0].toLowerCase(Locale.ROOT);
      if ((sub.equals("create") || sub.equals("set") || sub.equals("remove")) && args.length == 2) {
         return filter(new ArrayList<>(manager.getAllTagIds()), args[1]);
      }
      if (sub.equals("grant")) {
         if (args.length == 2) {
            return PlayerTabCompletion.onlineNamesIncludingSender(sender, args[1]);
         }
         if (args.length == 3) {
            return filter(new ArrayList<>(manager.getAllTagIds()), args[2]);
         }
      }
      if (sub.equals("group")) {
         if (args.length == 2) {
            return filter(List.of("create", "add", "remove", "grant"), args[1]);
         }
         String action = args[1].toLowerCase(Locale.ROOT);
         if (action.equals("create") && args.length == 3) {
            return filter(new ArrayList<>(manager.getAllGroupIds()), args[2]);
         }
         if ((action.equals("add") || action.equals("remove")) && args.length == 3) {
            return filter(new ArrayList<>(manager.getAllGroupIds()), args[2]);
         }
         if ((action.equals("add") || action.equals("remove")) && args.length == 4) {
            return filter(new ArrayList<>(manager.getAllTagIds()), args[3]);
         }
         if (action.equals("grant") && args.length == 3) {
            return PlayerTabCompletion.onlineNamesIncludingSender(sender, args[2]);
         }
         if (action.equals("grant") && args.length == 4) {
            return filter(new ArrayList<>(manager.getAllGroupIds()), args[3]);
         }
      }

      return Collections.emptyList();
   }

   private static List<String> filter(List<String> options, String prefix) {
      String lower = prefix.toLowerCase(Locale.ROOT);
      return options.stream().filter(option -> option.toLowerCase(Locale.ROOT).startsWith(lower)).collect(Collectors.toList());
   }
}
