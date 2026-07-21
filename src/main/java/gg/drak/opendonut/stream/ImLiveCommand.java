package gg.drak.opendonut.stream;

import gg.drak.opendonut.staff.StaffSupport;
import gg.drak.opendonut.staff.StaffTarget;
import gg.drak.opendonut.util.LegacyColors;
import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class ImLiveCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutcc.live.go-live";
   public static final String PERMISSION_OTHERS = "donutcc.live.go-live.others";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      StreamerService service = StreamerService.getInstance();
      if (service == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Streamer system is unavailable."));
         return true;
      }

      if (args.length < 1) {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /imlive <link> [streamer]"));
         return true;
      }

      String link = LiveAnnounce.normalizeLink(args[0]);
      if (link == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Please provide a valid stream link."));
         return true;
      }

      if (args.length >= 2) {
         if (!sender.hasPermission(PERMISSION_OTHERS)) {
            sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to announce for other streamers."));
            return true;
         }

         StaffTarget target = StaffSupport.resolvePlayer(args[1]).orElse(null);
         if (target == null) {
            StaffSupport.sendInvalidPlayer(sender);
            return true;
         }
         if (!service.isStreamer(target.uuid())) {
            sender.sendMessage(LegacyColors.color("#FF5555#FFFFFF" + target.name() + " #FF5555is not a registered streamer."));
            return true;
         }

         String display = service.getName(target.uuid());
         if (display == null || display.isBlank()) {
            display = target.name();
         }
         LiveAnnounce.broadcast(display, link);
         sender.sendMessage(LegacyColors.color("#00FC88Announced that #FFFFFF" + display + " #00FC88is live."));
         return true;
      }

      if (!(sender instanceof Player player)) {
         sender.sendMessage(LegacyColors.color("#FF5555Console must use: /imlive <link> <streamer>"));
         return true;
      }
      if (!player.hasPermission(PERMISSION)) {
         player.sendMessage(LegacyColors.color("#FF5555You don't have permission to go live."));
         return true;
      }
      if (!service.isStreamer(player.getUniqueId())) {
         player.sendMessage(LegacyColors.color("#FF5555Only registered streamers can use /imlive."));
         return true;
      }

      String display = service.getName(player.getUniqueId());
      if (display == null || display.isBlank()) {
         display = player.getName();
      }
      LiveAnnounce.broadcast(display, link);
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length == 1) {
         return List.of("https://");
      }
      if (args.length == 2 && sender.hasPermission(PERMISSION_OTHERS)) {
         StreamerService service = StreamerService.getInstance();
         if (service == null) {
            return Collections.emptyList();
         }
         return service.names(args[1]);
      }
      return Collections.emptyList();
   }
}
