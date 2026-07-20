package gg.drak.opendonut.leaderboards.gui;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.UUID;

public record LeaderboardEntry(int rank, UUID uuid, String playerName, double score, String scoreLabel) {
   private static final NumberFormat NUMBER = NumberFormat.getNumberInstance(Locale.US);

   public static LeaderboardEntry of(int rank, UUID uuid, String playerName, long score) {
      return new LeaderboardEntry(rank, uuid, safeName(playerName), score, NUMBER.format(score));
   }

   public static LeaderboardEntry of(int rank, UUID uuid, String playerName, double score) {
      String label = score == Math.rint(score)
         ? NUMBER.format((long) score)
         : NUMBER.format(score);
      return new LeaderboardEntry(rank, uuid, safeName(playerName), score, label);
   }

   private static String safeName(String playerName) {
      return playerName == null || playerName.isBlank() ? "Unknown" : playerName;
   }
}
