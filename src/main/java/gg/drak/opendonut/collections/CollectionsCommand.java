package gg.drak.opendonut.collections;

import gg.drak.opendonut.util.LegacyColors;
import gg.drak.opendonut.util.PlayerTabCompletion;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class CollectionsCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.collections";
   public static final String OTHERS_PERMISSION = "donutsmpcore.collections.others";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!(sender instanceof Player viewer)) {
         sender.sendMessage(LegacyColors.color("#FF5555Only players can use this command."));
         return true;
      }
      if (!viewer.hasPermission(PERMISSION)) {
         viewer.sendMessage(LegacyColors.color("#FF5555You don't have permission to use this command."));
         return true;
      }

      UUID targetUuid = viewer.getUniqueId();
      String targetName = viewer.getName();

      if (args.length >= 1) {
         if (!viewer.hasPermission(OTHERS_PERMISSION)) {
            viewer.sendMessage(LegacyColors.color("#FF5555You don't have permission to view other players' collections."));
            return true;
         }

         OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
         if (!target.hasPlayedBefore() && !target.isOnline()) {
            viewer.sendMessage(LegacyColors.color("#FF5555Unknown player: #FFFFFF" + args[0]));
            return true;
         }

         targetUuid = target.getUniqueId();
         targetName = target.getName() == null ? args[0] : target.getName();
      }

      CollectionsService service = CollectionsService.getInstance();
      if (service == null) {
         viewer.sendMessage(LegacyColors.color("#FF5555Collections are currently disabled."));
         return true;
      }
      // Always refresh before opening so progress is never stuck on a stale/empty cache.
      service.loadPlayer(targetUuid);

      new CollectionsMainGui(viewer, targetUuid, targetName).open();
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length != 1 || !sender.hasPermission(OTHERS_PERMISSION)) {
         return Collections.emptyList();
      }
      return PlayerTabCompletion.onlineNames(args[0]);
   }
}
