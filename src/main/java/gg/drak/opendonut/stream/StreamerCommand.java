package gg.drak.opendonut.stream;

import gg.drak.opendonut.staff.StaffSupport;
import gg.drak.opendonut.staff.StaffTarget;
import gg.drak.opendonut.util.LegacyColors;
import gg.drak.opendonut.util.PlayerTabCompletion;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

public final class StreamerCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutcc.live.streamer";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission(PERMISSION)) {
         sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to manage streamers."));
         return true;
      }

      StreamerService service = StreamerService.getInstance();
      if (service == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Streamer system is unavailable."));
         return true;
      }

      if (args.length == 0) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /streamer <add|remove|list> [player]"));
         return true;
      }

      String sub = args[0].toLowerCase(Locale.ROOT);
      return switch (sub) {
         case "add" -> this.handleAdd(sender, service, args);
         case "remove", "rm", "del", "delete" -> this.handleRemove(sender, service, args);
         case "list" -> this.handleList(sender, service);
         default -> {
            sender.sendMessage(LegacyColors.color("#FF5555Usage: /streamer <add|remove|list> [player]"));
            yield true;
         }
      };
   }

   private boolean handleAdd(CommandSender sender, StreamerService service, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /streamer add <player>"));
         return true;
      }

      StaffTarget target = StaffSupport.resolvePlayer(args[1]).orElse(null);
      if (target == null) {
         StaffSupport.sendInvalidPlayer(sender);
         return true;
      }

      if (service.isStreamer(target.uuid())) {
         sender.sendMessage(LegacyColors.color("#FFAA00#FFFFFF" + target.name() + " #FFAA00is already a streamer."));
         return true;
      }

      if (service.add(target.uuid(), target.name())) {
         sender.sendMessage(LegacyColors.color("#00FC88Added #FFFFFF" + target.name() + " #00FC88as a streamer."));
      } else {
         sender.sendMessage(LegacyColors.color("#FF5555Failed to add streamer."));
      }
      return true;
   }

   private boolean handleRemove(CommandSender sender, StreamerService service, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /streamer remove <player>"));
         return true;
      }

      StaffTarget target = StaffSupport.resolvePlayer(args[1]).orElse(null);
      UUID uuid = target == null ? null : target.uuid();
      String name = target == null ? args[1] : target.name();

      if (uuid == null || !service.isStreamer(uuid)) {
         // Allow removing by exact stored streamer name if offline lookup failed.
         uuid = null;
         for (Map.Entry<UUID, String> entry : service.list()) {
            if (entry.getValue() != null && entry.getValue().equalsIgnoreCase(args[1])) {
               uuid = entry.getKey();
               name = entry.getValue();
               break;
            }
         }
      }

      if (uuid == null || !service.isStreamer(uuid)) {
         sender.sendMessage(LegacyColors.color("#FF5555That player is not a registered streamer."));
         return true;
      }

      if (service.remove(uuid)) {
         sender.sendMessage(LegacyColors.color("#00FC88Removed #FFFFFF" + name + " #00FC88from streamers."));
      } else {
         sender.sendMessage(LegacyColors.color("#FF5555Failed to remove streamer."));
      }
      return true;
   }

   private boolean handleList(CommandSender sender, StreamerService service) {
      List<Map.Entry<UUID, String>> entries = service.list();
      if (entries.isEmpty()) {
         sender.sendMessage(LegacyColors.color("#AAAAAANo streamers registered."));
         return true;
      }

      sender.sendMessage(LegacyColors.color("#FF5555&lStreamers #AAAAAA(" + entries.size() + ")"));
      for (Map.Entry<UUID, String> entry : entries) {
         sender.sendMessage(LegacyColors.color(" #FF5555• #FFFFFF" + entry.getValue()));
      }
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (!sender.hasPermission(PERMISSION)) {
         return Collections.emptyList();
      }

      if (args.length == 1) {
         ArrayList<String> options = new ArrayList<>();
         for (String option : List.of("add", "remove", "list")) {
            if (option.startsWith(args[0].toLowerCase(Locale.ROOT))) {
               options.add(option);
            }
         }
         return options;
      }

      if (args.length == 2) {
         String sub = args[0].toLowerCase(Locale.ROOT);
         if ("add".equals(sub)) {
            return PlayerTabCompletion.onlineNames(args[1]);
         }
         if ("remove".equals(sub) || "rm".equals(sub) || "del".equals(sub) || "delete".equals(sub)) {
            StreamerService service = StreamerService.getInstance();
            if (service == null) {
               return Collections.emptyList();
            }
            return service.names(args[1]);
         }
      }
      return Collections.emptyList();
   }
}
