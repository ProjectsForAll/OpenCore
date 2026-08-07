package gg.drak.opendonut.leaderboards.gui;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.util.LegacyColors;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;

/**
 * Opens leaderboard GUIs from {@link LeaderboardCache} when available, then always
 * reloads that board asynchronously and recaches the result.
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
      openAsync(viewer, titleRaw, scoreNoun, null, loader, backAction);
   }

   public static void openAsync(
      Player viewer,
      String titleRaw,
      String scoreNoun,
      String cacheKey,
      Supplier<List<LeaderboardEntry>> loader,
      Runnable backAction
   ) {
      if (viewer == null || !viewer.isOnline()) {
         return;
      }

      DonutSMPCore plugin = DonutSMPCore.getInstance();
      LeaderboardCache cache = LeaderboardCache.getInstance();
      List<LeaderboardEntry> cached = (cacheKey != null && cache != null) ? cache.get(cacheKey) : null;

      if (cached != null) {
         // Instant open from cache, then refresh in the background.
         new AsyncHeadLeaderboardGui(viewer, titleRaw, scoreNoun, cached, 0, backAction).open();
      } else {
         viewer.sendMessage(LegacyColors.color("#AAAAAALoading leaderboard..."));
      }

      Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
         List<LeaderboardEntry> entries;
         try {
            if (cacheKey != null && cache != null) {
               entries = cache.reload(cacheKey, loader);
            } else {
               entries = loader == null ? List.of() : loader.get();
            }
         } catch (Exception exception) {
            plugin.getLogger().warning("[Leaderboard] Failed to load rows: " + exception.getMessage());
            entries = cached != null ? cached : List.of();
         }

         List<LeaderboardEntry> finalEntries = entries == null ? List.of() : List.copyOf(entries);
         Bukkit.getScheduler().runTask(plugin, () -> {
            if (!viewer.isOnline()) {
               return;
            }
            int page = 0;
            if (cached != null) {
               // Only replace the open GUI when the player is still on this board.
               InventoryHolder holder = viewer.getOpenInventory().getTopInventory().getHolder();
               if (!(holder instanceof AsyncHeadLeaderboardGui openGui)
                  || !Objects.equals(openGui.getTitleRaw(), titleRaw)) {
                  return;
               }
               page = openGui.getPage();
            }
            new AsyncHeadLeaderboardGui(viewer, titleRaw, scoreNoun, finalEntries, page, backAction).open();
         });
      });
   }
}
