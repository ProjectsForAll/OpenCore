package gg.drak.opendonut.leaderboards.gui;

import gg.drak.opendonut.DonutSMPCore;
import java.util.List;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/**
 * Loads leaderboard rows off the main thread, then opens the head GUI on the entity thread.
 */
public final class LeaderboardOpen {
   private LeaderboardOpen() {
   }

   public static void openAsync(
      Player viewer,
      String titleRaw,
      String scoreNoun,
      Supplier<List<LeaderboardEntry>> loader,
      Runnable backAction
   ) {
      if (viewer == null || !viewer.isOnline()) {
         return;
      }

      DonutSMPCore plugin = DonutSMPCore.getInstance();
      viewer.sendMessage(gg.drak.opendonut.util.LegacyColors.color("#AAAAAALoading leaderboard..."));
      Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
         List<LeaderboardEntry> entries;
         try {
            entries = loader.get();
         } catch (Exception exception) {
            plugin.getLogger().warning("[Leaderboard] Failed to load rows: " + exception.getMessage());
            entries = List.of();
         }

         List<LeaderboardEntry> finalEntries = entries == null ? List.of() : List.copyOf(entries);
         Bukkit.getScheduler().runTask(plugin, () -> {
            if (!viewer.isOnline()) {
               return;
            }
            new AsyncHeadLeaderboardGui(viewer, titleRaw, scoreNoun, finalEntries, 0, backAction).open();
         });
      });
   }
}
