package skido;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.duels.DuelSafety;
import gg.drak.opendonut.libs.folialib.wrapper.task.WrappedTask;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/**
 * Duel session. Ends with Victory/Defeat titles, then returns both players after a short delay
 * (no loot phase, no real item loss).
 */
public class oOKo0KKoOK {
   private final UUID player1;
   private final UUID player2;
   private final oOKoOo0KoOK arena;
   private final int maxMinutes;
   private final long startTime;
   private Location player1OldLocation;
   private Location player2OldLocation;
   private GameMode player1OldGameMode;
   private GameMode player2OldGameMode;
   private UUID winner;
   private UUID loser;
   private boolean ended;
   private boolean winnerCollectingLoot;
   private WrappedTask duelTimer;
   private WrappedTask returnTimer;
   private int lootSecondsRemaining;

   public oOKo0KKoOK(UUID player1, UUID player2, oOKoOo0KoOK arena, int maxMinutes) {
      this.player1 = player1;
      this.player2 = player2;
      this.arena = arena;
      this.maxMinutes = maxMinutes;
      this.startTime = System.currentTimeMillis();
      this.ended = false;
      this.winnerCollectingLoot = false;
      this.lootSecondsRemaining = 0;
   }

   public UUID getPlayer1() {
      return player1;
   }

   public UUID getPlayer2() {
      return player2;
   }

   public oOKoOo0KoOK getArena() {
      return arena;
   }

   public int getMaxMinutes() {
      return maxMinutes;
   }

   public long getStartTime() {
      return startTime;
   }

   public boolean isEnded() {
      return ended;
   }

   public UUID getWinner() {
      return winner;
   }

   public UUID getLoser() {
      return loser;
   }

   public boolean isParticipant(UUID uuid) {
      return player1.equals(uuid) || player2.equals(uuid);
   }

   public UUID getOpponent(UUID uuid) {
      if (player1.equals(uuid)) {
         return player2;
      }
      if (player2.equals(uuid)) {
         return player1;
      }
      return null;
   }

   public Location getPlayer1OldLocation() {
      return player1OldLocation;
   }

   public void setPlayer1OldLocation(Location location) {
      this.player1OldLocation = location;
   }

   public Location getPlayer2OldLocation() {
      return player2OldLocation;
   }

   public void setPlayer2OldLocation(Location location) {
      this.player2OldLocation = location;
   }

   public GameMode getPlayer1OldGameMode() {
      return player1OldGameMode;
   }

   public void setPlayer1OldGameMode(GameMode gameMode) {
      this.player1OldGameMode = gameMode;
   }

   public GameMode getPlayer2OldGameMode() {
      return player2OldGameMode;
   }

   public void setPlayer2OldGameMode(GameMode gameMode) {
      this.player2OldGameMode = gameMode;
   }

   public Location getOldLocation(UUID uuid) {
      if (player1.equals(uuid)) {
         return player1OldLocation;
      }
      if (player2.equals(uuid)) {
         return player2OldLocation;
      }
      return null;
   }

   public GameMode getOldGameMode(UUID uuid) {
      if (player1.equals(uuid)) {
         return player1OldGameMode;
      }
      if (player2.equals(uuid)) {
         return player2OldGameMode;
      }
      return null;
   }

   public boolean isWinnerCollectingLoot() {
      return winnerCollectingLoot;
   }

   public boolean isInvulnerable(UUID uuid) {
      return ended && uuid != null && uuid.equals(winner);
   }

   public void endDuel(UUID winnerId, UUID loserId) {
      if (ended) {
         return;
      }

      ended = true;
      winner = winnerId;
      loser = loserId;
      winnerCollectingLoot = false;
      cancelDuelTimerOnly();

      if (winnerId != null) {
         KKKKoOK.getInstance().recordWin(winnerId);
      }
      if (loserId != null) {
         KKKKoOK.getInstance().recordLoss(loserId);
      }

      Player winnerPlayer = winnerId == null ? null : Bukkit.getPlayer(winnerId);
      Player loserPlayer = loserId == null ? null : Bukkit.getPlayer(loserId);

      if (loserPlayer != null && loserPlayer.isOnline()) {
         oOKoOoOK.getInstance().runAtEntity(loserPlayer, () -> {
            loserPlayer.setGameMode(GameMode.SPECTATOR);
            String title = KoOKKo0K.color(oOo0o0o0KoOK.get("duels.lost", "&c&lDEFEAT! &7You lost the duel."));
            loserPlayer.sendTitle(title, "", 10, 60, 10);
            loserPlayer.sendMessage(oOo0o0o0KoOK.get("duels.lost", "&c&lDEFEAT! &7You lost the duel."));
         });
      }

      if (winnerPlayer != null && winnerPlayer.isOnline()) {
         oOKoOoOK.getInstance().runAtEntity(winnerPlayer, () -> {
            String title = KoOKKo0K.color(oOo0o0o0KoOK.get("duels.won", "&6&lVICTORY! &aYou won the duel!"));
            winnerPlayer.sendTitle(title, "", 10, 60, 10);
            winnerPlayer.sendMessage(oOo0o0o0KoOK.get("duels.won", "&6&lVICTORY! &aYou won the duel!"));
            winnerPlayer.playSound(winnerPlayer.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 1.0F);
         });
      }

      int delaySeconds = Math.max(0, DonutSMPCore.getInstance().getConfig().getInt("duels.return-delay-seconds", 5));
      if (winnerPlayer != null) {
         DuelSafety.sendReturningHint(winnerPlayer, delaySeconds);
      }
      if (loserPlayer != null) {
         DuelSafety.sendReturningHint(loserPlayer, delaySeconds);
      }

      long delayTicks = Math.max(1L, delaySeconds * 20L);
      returnTimer = oOKoOoOK.getInstance().runLater(this::finishAndReturnBoth, delayTicks);
   }

   private void finishAndReturnBoth() {
      returnTimer = null;
      oOKo0oOo0K manager = oOKo0oOo0K.getInstance();
      if (manager == null) {
         return;
      }

      Player p1 = Bukkit.getPlayer(player1);
      Player p2 = Bukkit.getPlayer(player2);
      if (p1 != null && p1.isOnline() && manager.isInDuel(player1)) {
         manager.forceLeave(p1);
         return;
      }
      if (p2 != null && p2.isOnline() && manager.isInDuel(player2)) {
         manager.forceLeave(p2);
      }
   }

   public void startDuelTimer() {
      final int[] remaining = new int[]{Math.max(1, maxMinutes) * 60};
      duelTimer = oOKoOoOK.getInstance().runTimer(() -> {
         if (ended) {
            cancelDuelTimerOnly();
            return;
         }
         remaining[0]--;
         if (remaining[0] <= 0) {
            cancelDuelTimerOnly();
            oOKo0oOo0K.getInstance().endDuelDraw(this);
         }
      }, 20L, 20L);
   }

   public void cancelTimers() {
      cancelDuelTimerOnly();
      if (returnTimer != null) {
         returnTimer.cancel();
         returnTimer = null;
      }
      winnerCollectingLoot = false;
   }

   private void cancelDuelTimerOnly() {
      if (duelTimer != null) {
         duelTimer.cancel();
         duelTimer = null;
      }
   }

   public void stopWinnerMusic(Player player) {
      if (player != null && player.isOnline()) {
         player.stopSound(Sound.MUSIC_DISC_BLOCKS);
         player.stopSound(Sound.UI_TOAST_CHALLENGE_COMPLETE);
      }
   }

   public int getRemainingSeconds() {
      long elapsed = (System.currentTimeMillis() - startTime) / 1000L;
      return (int) Math.max(0L, (maxMinutes * 60L) - elapsed);
   }
}
