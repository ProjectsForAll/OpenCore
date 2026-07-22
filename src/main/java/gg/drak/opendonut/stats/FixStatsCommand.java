package gg.drak.opendonut.stats;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.collections.CollectionsService;
import gg.drak.opendonut.progression.ProgressionService;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

/**
 * Admin command: recompute stars/progression (and collections) from vanilla Minecraft
 * statistics and persist the result to the database.
 */
public final class FixStatsCommand implements CommandExecutor, TabCompleter {
   public static final String PERMISSION = "donutsmpcore.stats.fix";

   @Override
   public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
      if (!sender.hasPermission(PERMISSION)) {
         sender.sendMessage(LegacyColors.color("#FF5555You don't have permission to fix stats."));
         return true;
      }

      ProgressionService progression = ProgressionService.getInstance();
      CollectionsService collections = CollectionsService.getInstance();
      if (progression == null && collections == null) {
         sender.sendMessage(LegacyColors.color("#FF5555Progression and collections are both disabled."));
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
         sender.sendMessage(LegacyColors.color("#FF5555Usage: /fixstats <player>"));
         return true;
      }

      Player syncTarget = target;
      long starsBefore = progression == null
         ? 0L
         : PlayerStatsMiddleware.get().getStars(syncTarget.getUniqueId());

      sender.sendMessage(LegacyColors.color(
         "#AAAAAAFixing stats for #FFFFFF" + syncTarget.getName()
            + "#AAAAAA from vanilla Minecraft statistics and saving to the database..."
      ));

      Bukkit.getScheduler().runTaskAsynchronously(DonutSMPCore.getInstance(), () -> {
         Map<?, ?> progressionPreview = progression == null
            ? Map.of()
            : VanillaProgressionSync.compute(syncTarget);
         Map<?, ?> collectionsPreview = collections == null
            ? Map.of()
            : VanillaCollectionsSync.compute(syncTarget);

         Bukkit.getScheduler().runTask(DonutSMPCore.getInstance(), () -> {
            if (!syncTarget.isOnline()) {
               sender.sendMessage(LegacyColors.color(
                  "#FF5555" + syncTarget.getName() + " went offline before stats could be saved."
               ));
               return;
            }

            VanillaProgressionSync.SyncResult progResult = progression == null
               ? VanillaProgressionSync.SyncResult.failed("Progression disabled.")
               : VanillaProgressionSync.applyToDatabase(syncTarget);

            VanillaCollectionsSync.SyncResult collResult = collections == null
               ? VanillaCollectionsSync.SyncResult.failed("Collections disabled.")
               : VanillaCollectionsSync.applyToDatabase(syncTarget);

            long starsAfter = progression == null
               ? 0L
               : PlayerStatsMiddleware.get().getStars(syncTarget.getUniqueId());

            if (progression != null) {
               PlayerStatsMiddleware.get().notifyStarUpsIfNeeded(syncTarget.getUniqueId());
            }

            sender.sendMessage(LegacyColors.color(
               "#00FC88Fixed stats for #FFFFFF" + syncTarget.getName() + "#00FC88."
            ));
            if (progression != null) {
               sender.sendMessage(LegacyColors.color(
                  "#AAAAAAProgression: #FFFFFF" + progResult.message()
                     + " #AAAAAA| Stars: #FFD700" + starsBefore + " #AAAAAA→ #FFD700" + starsAfter
                     + " #AAAAAA(" + progressionPreview.size() + " fields scanned)"
               ));
            }
            if (collections != null) {
               sender.sendMessage(LegacyColors.color(
                  "#AAAAAACollections: #FFFFFF" + collResult.message()
                     + " #AAAAAA(" + collectionsPreview.size() + " collections scanned)"
               ));
            }
            if (syncTarget != sender) {
               syncTarget.sendMessage(LegacyColors.color(
                  "#00FC88Your progression/collection stats were rebuilt from vanilla Minecraft statistics."
               ));
            }
         });
      });
      return true;
   }

   @Override
   public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
      if (args.length != 1 || !sender.hasPermission(PERMISSION)) {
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
