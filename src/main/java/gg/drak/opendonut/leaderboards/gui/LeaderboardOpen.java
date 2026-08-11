package gg.drak.opendonut.leaderboards.gui;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.util.LegacyColors;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;
import skido.oOKoOoOK;

/**
 * Opens leaderboard GUIs from a warm {@link LeaderboardCache} when available, then always
 * reloads that board on a dedicated executor and recaches the result.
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
      // Empty lists are not a warm cache — show loading and fetch for real.
      boolean warm = cached != null && !cached.isEmpty();
      AtomicBoolean opened = new AtomicBoolean(false);

      if (warm) {
         runOnPlayer(viewer, () -> {
            if (!viewer.isOnline() || opened.get()) {
               return;
            }
            new AsyncHeadLeaderboardGui(viewer, titleRaw, scoreNoun, cached, 0, backAction).open();
            opened.set(true);
         });
      } else {
         viewer.sendMessage(LegacyColors.color("#AAAAAALoading leaderboard..."));
      }

      LeaderboardCache.loadAsync(() -> {
         List<LeaderboardEntry> entries;
         try {
            entries = loader == null ? List.of() : loader.get();
            if (entries == null) {
               entries = List.of();
            }
            if (cacheKey != null && cache != null && (!entries.isEmpty() || !warm)) {
               cache.put(cacheKey, entries);
            }
         } catch (Exception exception) {
            plugin.getLogger().warning("[Leaderboard] Failed to load rows: " + exception.getMessage());
            entries = warm ? cached : List.of();
         }

         List<LeaderboardEntry> finalEntries = List.copyOf(entries);
         runOnPlayer(viewer, () -> {
            if (!viewer.isOnline()) {
               return;
            }

            int page = 0;
            InventoryHolder holder = viewer.getOpenInventory().getTopInventory().getHolder();
            boolean viewingThis = holder instanceof AsyncHeadLeaderboardGui openGui
               && Objects.equals(openGui.getTitleRaw(), titleRaw);
            if (viewingThis) {
               page = ((AsyncHeadLeaderboardGui) holder).getPage();
            } else if (opened.get()) {
               // Player left the preview board; cache is already updated.
               return;
            }

            new AsyncHeadLeaderboardGui(viewer, titleRaw, scoreNoun, finalEntries, page, backAction).open();
            opened.set(true);
         });
      });
   }

   private static void runOnPlayer(Player player, Runnable task) {
      try {
         oOKoOoOK scheduler = oOKoOoOK.getInstance();
         if (scheduler != null) {
            scheduler.runAtEntity(player, task);
            return;
         }
      } catch (Throwable ignored) {
         // Fall through to Bukkit scheduler.
      }
      DonutSMPCore plugin = DonutSMPCore.getInstance();
      if (plugin != null) {
         plugin.getServer().getScheduler().runTask(plugin, task);
      }
   }
}
