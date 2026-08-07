package gg.drak.opendonut.leaderboards.gui;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.util.LegacyColors;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;

/**
 * Opens leaderboard GUIs from {@link LeaderboardCache} when available, then always
 * reloads that board asynchronously and recaches the result.
 *
 * <p>GUI opens are always scheduled for the next main-thread tick so they are not
 * cancelled by the originating {@code InventoryClickEvent}.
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
      if (plugin == null) {
         return;
      }

      LeaderboardCache cache = LeaderboardCache.getInstance();
      List<LeaderboardEntry> cached = (cacheKey != null && cache != null) ? cache.get(cacheKey) : null;
      AtomicLong version = new AtomicLong(0L);

      if (cached != null) {
         long cacheVersion = version.get();
         Bukkit.getScheduler().runTask(plugin, () -> {
            if (!viewer.isOnline() || version.get() != cacheVersion) {
               return;
            }
            new AsyncHeadLeaderboardGui(viewer, titleRaw, scoreNoun, cached, 0, backAction).open();
         });
      } else {
         viewer.sendMessage(LegacyColors.color("#AAAAAALoading leaderboard..."));
      }

      Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
         List<LeaderboardEntry> entries;
         try {
            if (cacheKey != null && cache != null) {
               entries = cache.reload(cacheKey, loader);
            } else if (loader != null) {
               entries = loader.get();
            } else {
               entries = List.of();
            }
         } catch (Exception exception) {
            plugin.getLogger().warning("[Leaderboard] Failed to load rows: " + exception.getMessage());
            entries = cached != null ? cached : List.of();
         }

         List<LeaderboardEntry> finalEntries = entries == null ? List.of() : List.copyOf(entries);
         long freshVersion = version.incrementAndGet();
         Bukkit.getScheduler().runTask(plugin, () -> {
            if (!viewer.isOnline() || version.get() != freshVersion) {
               return;
            }

            int page = 0;
            InventoryHolder holder = viewer.getOpenInventory().getTopInventory().getHolder();
            if (holder instanceof AsyncHeadLeaderboardGui openGui
               && Objects.equals(openGui.getTitleRaw(), titleRaw)) {
               page = openGui.getPage();
            }

            new AsyncHeadLeaderboardGui(viewer, titleRaw, scoreNoun, finalEntries, page, backAction).open();
         });
      });
   }
}
