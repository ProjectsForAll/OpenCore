package gg.drak.opendonut.stats;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.collections.CollectionsService;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class CollSyncStatsCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.collections.syncstats";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission(PERMISSION)) {
         sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to sync collection stats."));
         return true;
      }
      if (CollectionsService.getInstance() == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Collections are currently disabled."));
         return true;
      }

      Player target;
      if (args.length >= 1) {
         target = Bukkit.getPlayerExact(args[0]);
         if (target == null) {
            sender.sendMessage(LegacyColors.color("#FF5555Player must be online: #FFFFFF" + args[0]));
            return true;
         }
      } else if (sender instanceof Player player) {
         target = player;
      } else {
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /collsyncstats <player>"));
         return true;
      }

      Player syncTarget = target;
      sender.sendMessage(LegacyColors.color("#AAAAAASyncing vanilla stats into collections for #FFFFFF" + syncTarget.getName() + "#AAAAAA..."));
      Bukkit.getScheduler().runTaskAsynchronously(DonutSMPCore.getInstance(), () -> {
         var totals = VanillaCollectionsSync.compute(syncTarget);
         Bukkit.getScheduler().runTask(DonutSMPCore.getInstance(), () -> {
            VanillaCollectionsSync.SyncResult result = VanillaCollectionsSync.apply(syncTarget, totals);
            sender.sendMessage(LegacyColors.color(
               (result.success() ? "#00FC88" : "#FF5555") + result.message()
            ));
         });
      });
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length != 1) {
         return Collections.emptyList();
      }
      String prefix = args[0].toLowerCase(Locale.ROOT);
      List<String> names = new ArrayList<>();
      for (Player online : Bukkit.getOnlinePlayers()) {
         if (online.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
            names.add(online.getName());
         }
      }
      return names;
   }
}
