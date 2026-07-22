package gg.drak.opendonut.stats;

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
         sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to preview collection stats."));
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

      if (!VanillaStatsConfig.useCollectionsVanillaStats()) {
         sender.sendMessage(LegacyColors.color(
            "#FFAA00Vanilla collections sync is disabled. Enable #FFFFFFcollections.use-vanilla-stats #FFAA00first."
         ));
         return true;
      }

      Player syncTarget = target;
      sender.sendMessage(LegacyColors.color(
         "#AAAAAAReading vanilla stats for #FFFFFF" + syncTarget.getName()
            + "#AAAAAA (read-through, nothing is saved)..."
      ));
      Bukkit.getScheduler().runTaskAsynchronously(
         gg.drak.opendonut.DonutSMPCore.getInstance(),
         () -> {
            var totals = VanillaCollectionsSync.compute(syncTarget);
            Bukkit.getScheduler().runTask(gg.drak.opendonut.DonutSMPCore.getInstance(), () -> {
               sender.sendMessage(LegacyColors.color(
                  "#00FC88Vanilla collection counters for #FFFFFF" + syncTarget.getName()
                     + "#00FC88 (" + totals.size() + " collections)."
               ));
               VanillaCollectionsSync.SyncResult result = VanillaCollectionsSync.preview(syncTarget);
               sender.sendMessage(LegacyColors.color("#AAAAAA" + result.message()));
            });
         }
      );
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
