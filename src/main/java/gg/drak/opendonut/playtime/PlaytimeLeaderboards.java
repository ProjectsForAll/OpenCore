package gg.drak.opendonut.playtime;

import gg.drak.opendonut.leaderboards.gui.LeaderboardCache;
import gg.drak.opendonut.leaderboards.gui.LeaderboardEntry;
import gg.drak.opendonut.leaderboards.gui.LeaderboardOpen;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;
import org.bukkit.entity.Player;

public final class PlaytimeLeaderboards {
   private static final int MAX_ENTRIES = 100;

   private PlaytimeLeaderboards() {
   }

   public static long ticks(OfflinePlayer player) {
      if (player == null) {
         return 0L;
      }
      try {
         return Math.max(0, player.getStatistic(Statistic.PLAY_ONE_MINUTE));
      } catch (IllegalArgumentException | IllegalStateException ignored) {
         return 0L;
      }
   }

   public static List<LeaderboardEntry> loadTop() {
      ArrayList<TimedPlayer> timed = new ArrayList<>();
      for (OfflinePlayer offline : Bukkit.getOfflinePlayers()) {
         if (offline == null || offline.getUniqueId() == null) {
            continue;
         }
         if (!offline.hasPlayedBefore() && !offline.isOnline()) {
            continue;
         }
         long ticks = ticks(offline);
         if (ticks <= 0L) {
            continue;
         }
         String name = offline.getName();
         if (name == null || name.isBlank()) {
            name = "Unknown";
         }
         timed.add(new TimedPlayer(offline.getUniqueId(), name, ticks));
      }

      timed.sort(Comparator.comparingLong(TimedPlayer::ticks).reversed());
      int limit = Math.min(MAX_ENTRIES, timed.size());
      ArrayList<LeaderboardEntry> entries = new ArrayList<>(limit);
      for (int i = 0; i < limit; i++) {
         TimedPlayer row = timed.get(i);
         entries.add(new LeaderboardEntry(
            i + 1,
            row.uuid(),
            row.name(),
            row.ticks(),
            PlaytimeFormat.format(row.ticks())
         ));
      }
      return entries;
   }

   public static void openTop(Player viewer, Runnable backAction) {
      LeaderboardOpen.openAsync(
         viewer,
         "#FFE600&lPlaytime Top",
         "playtime",
         LeaderboardCache.PLAYTIME_TOP,
         PlaytimeLeaderboards::loadTop,
         backAction
      );
   }

   private record TimedPlayer(UUID uuid, String name, long ticks) {
   }
}
