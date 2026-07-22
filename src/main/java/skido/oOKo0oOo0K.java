package skido;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.duels.DuelSafety;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.chat.ClickEvent.Action;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import org.bukkit.scoreboard.Team;

/**
 * Duel manager override: fight with item copies, no loot phase, return both players cleanly.
 */
public class oOKo0oOo0K {
   private static oOKo0oOo0K instance;
   private static final int DUEL_REQUESTS_SLOT = 27;

   private final Map<UUID, oOKo0KKoOK> activeDuels = new ConcurrentHashMap<>();
   private final Map<String, KoOKoOKoOK> pendingRequests = new ConcurrentHashMap<>();
   private final Map<UUID, Scoreboard> originalScoreboards = new ConcurrentHashMap<>();

   private oOKo0oOo0K() {
      Ko0oOKoOK.getInstance();
      startCleanupTask();
   }

   public static oOKo0oOo0K getInstance() {
      if (instance == null) {
         instance = new oOKo0oOo0K();
      }
      return instance;
   }

   private void startCleanupTask() {
      oOKoOoOK.getInstance().runTimer(
         () -> pendingRequests.entrySet().removeIf(entry -> entry.getValue().isExpired()),
         1200L,
         1200L
      );
   }

   public boolean isInDuel(UUID uuid) {
      return activeDuels.containsKey(uuid);
   }

   public oOKo0KKoOK getDuel(UUID uuid) {
      return activeDuels.get(uuid);
   }

   public Map<String, KoOKoOKoOK> getPendingRequests() {
      return pendingRequests;
   }

   public boolean hasPendingRequest(UUID sender, UUID target) {
      KoOKoOKoOK request = pendingRequests.get(KoOKoOKoOK.makeKey(sender, target));
      return request != null && !request.isExpired();
   }

   public KoOKoOKoOK getRequestFor(UUID target) {
      for (KoOKoOKoOK request : pendingRequests.values()) {
         if (request.getTarget().equals(target) && !request.isExpired()) {
            return request;
         }
      }
      return null;
   }

   public KoOKoOKoOK getRequestFrom(UUID sender) {
      for (KoOKoOKoOK request : pendingRequests.values()) {
         if (request.getSender().equals(sender) && !request.isExpired()) {
            return request;
         }
      }
      return null;
   }

   public boolean hasDuelRequestsEnabled(Player player) {
      return KKo0o0K.getInstance().isEnabled(player, DUEL_REQUESTS_SLOT);
   }

   public void sendDuelRequest(Player sender, Player target, String arenaName, int maxMinutes) {
      if (isInDuel(sender.getUniqueId())) {
         KoOKKo0K.sendActionBarAndChat(sender, "#FF5555You are already in a duel!");
         return;
      }
      if (isInDuel(target.getUniqueId())) {
         KoOKKo0K.sendActionBarAndChat(sender, "#FF5555That player is already in a duel!");
         return;
      }
      if (!hasDuelRequestsEnabled(target)) {
         KoOKKo0K.sendActionBarAndChat(sender, "#FF5555" + target.getName() + " has disabled duel requests.");
         return;
      }

      String key = KoOKoOKoOK.makeKey(sender.getUniqueId(), target.getUniqueId());
      KoOKoOKoOK existing = pendingRequests.get(key);
      if (existing != null && !existing.isExpired()) {
         KoOKKo0K.sendActionBarAndChat(sender, "#FF5555You already sent a duel request to that player!");
         return;
      }

      oOKoOo0KoOK arena = Ko0oOKoOK.getInstance().getArena(arenaName);
      if (arena == null || !arena.isReady()) {
         KoOKKo0K.sendActionBarAndChat(sender, "#FF5555That arena is not ready!");
         return;
      }

      pendingRequests.put(key, new KoOKoOKoOK(sender.getUniqueId(), target.getUniqueId(), arenaName, maxMinutes));
      KoOKKo0K.sendActionBarAndChat(sender, "#AAAAAAYou sent a duel to #00A6FF" + target.getName());

      String invite = oOo0o0o0KoOK.get("duels.invite-received")
         .replace("%player%", sender.getName())
         .replace("%arena%", arena.getName())
         .replace("%region%", arena.getRegion());
      target.sendMessage(invite);

      TextComponent accept = new TextComponent(KoOKKo0K.color(oOo0o0o0KoOK.get("duels.accept-click", "#00A6FF[CLICK TO ACCEPT] ")));
      accept.setClickEvent(new ClickEvent(Action.RUN_COMMAND, "/duel accept " + sender.getName()));
      TextComponent hint = new TextComponent(KoOKKo0K.color("#AAAAAAor type #00A6FF/duel accept " + sender.getName()));
      target.spigot().sendMessage(accept, hint);
   }

   public void acceptDuel(Player acceptor, String senderName) {
      Player sender = Bukkit.getPlayer(senderName);
      if (sender == null || !sender.isOnline()) {
         KoOKKo0K.sendActionBarAndChat(acceptor, "#FF5555That player is not online!");
         return;
      }

      KoOKoOKoOK matched = null;
      for (KoOKoOKoOK request : pendingRequests.values()) {
         if (!request.getTarget().equals(acceptor.getUniqueId()) || request.isExpired()) {
            continue;
         }
         Player requestSender = Bukkit.getPlayer(request.getSender());
         if (requestSender != null && requestSender.getName().equalsIgnoreCase(senderName)) {
            matched = request;
            break;
         }
      }

      if (matched == null) {
         KoOKKo0K.sendActionBarAndChat(acceptor, "#FF5555No pending duel request from that player!");
         return;
      }

      pendingRequests.remove(matched.getKey());
      startDuel(sender, acceptor, matched.getArenaName(), matched.getMaxMinutes());
   }

   public void startDuel(Player player1, Player player2, String arenaName, int maxMinutes) {
      oOKoOo0KoOK arena = Ko0oOKoOK.getInstance().getArena(arenaName);
      if (arena == null || !arena.isAvailable()) {
         KoOKKo0K.sendActionBarAndChat(player1, "#FF5555No available arena!");
         KoOKKo0K.sendActionBarAndChat(player2, "#FF5555No available arena!");
         return;
      }
      startDuel(player1, player2, arena, maxMinutes);
   }

   public void startDuel(Player player1, Player player2, oOKoOo0KoOK arena, int maxMinutes) {
      if (arena == null || !arena.isAvailable()) {
         KoOKKo0K.sendActionBarAndChat(player1, "#FF5555No available arena!");
         KoOKKo0K.sendActionBarAndChat(player2, "#FF5555No available arena!");
         return;
      }

      arena.setInUse(true);
      oOKo0KKoOK duel = new oOKo0KKoOK(player1.getUniqueId(), player2.getUniqueId(), arena, maxMinutes);
      // Capture accept/pre-transfer location (same-server) or arrival location (cross-server).
      duel.setPlayer1OldLocation(player1.getLocation().clone());
      duel.setPlayer2OldLocation(player2.getLocation().clone());
      duel.setPlayer1OldGameMode(player1.getGameMode());
      duel.setPlayer2OldGameMode(player2.getGameMode());

      originalScoreboards.put(player1.getUniqueId(), player1.getScoreboard());
      originalScoreboards.put(player2.getUniqueId(), player2.getScoreboard());
      activeDuels.put(player1.getUniqueId(), duel);
      activeDuels.put(player2.getUniqueId(), duel);

      DuelSafety.armFightCopies(player1);
      DuelSafety.armFightCopies(player2);

      oOKoOoOK scheduler = oOKoOoOK.getInstance();
      scheduler.runAtEntity(player1, () -> scheduler.teleportAsync(player1, arena.getPlayer1Spawn(), () -> player1.setGameMode(GameMode.SURVIVAL)));
      scheduler.runAtEntity(player2, () -> scheduler.teleportAsync(player2, arena.getPlayer2Spawn(), () -> player2.setGameMode(GameMode.SURVIVAL)));

      setupDuelTab(player1, player2);

      int winrate1 = calculateWinrate(player1.getUniqueId());
      int winrate2 = calculateWinrate(player2.getUniqueId());
      scheduler.runLater(() -> {
         player1.sendTitle(KoOKKo0K.color("&aFight!"), "", 10, 40, 10);
         player2.sendTitle(KoOKKo0K.color("&aFight!"), "", 10, 40, 10);
         player1.playSound(player1.getLocation(), Sound.ENTITY_EVOKER_PREPARE_ATTACK, 1.0F, 1.0F);
         player2.playSound(player2.getLocation(), Sound.ENTITY_EVOKER_PREPARE_ATTACK, 1.0F, 1.0F);
         KoOKKo0K.sendActionBar(player1, "&7Your opponent #2399FF" + player2.getName() + " &7has a #2399FF" + winrate2 + "% &7winrate. Good luck!");
         KoOKKo0K.sendActionBar(player2, "&7Your opponent #2399FF" + player1.getName() + " &7has a #2399FF" + winrate1 + "% &7winrate. Good luck!");
         player1.sendMessage(oOo0o0o0KoOK.get("duels.started", "&aFight!"));
         player2.sendMessage(oOo0o0o0KoOK.get("duels.started", "&aFight!"));
         player1.sendMessage(oOo0o0o0KoOK.get("duels.leave-hint", "#AAAAAAType #00FC88/leave#AAAAAA to forfeit."));
         player2.sendMessage(oOo0o0o0KoOK.get("duels.leave-hint", "#AAAAAAType #00FC88/leave#AAAAAA to forfeit."));
         duel.startDuelTimer();
      }, 20L);
   }

   private int calculateWinrate(UUID uuid) {
      int wins = KKKKoOK.getInstance().getPlayerWins(uuid);
      int losses = KKKKoOK.getInstance().getPlayerLosses(uuid);
      int total = wins + losses;
      if (total == 0) {
         return 0;
      }
      return (int) Math.round((wins * 100.0D) / total);
   }

   private void setupDuelTab(Player player1, Player player2) {
      for (Player online : Bukkit.getOnlinePlayers()) {
         if (!online.equals(player1) && !online.equals(player2)) {
            player1.hidePlayer(DonutSMPCore.getInstance(), online);
            player2.hidePlayer(DonutSMPCore.getInstance(), online);
         }
      }

      Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
      Team team = board.registerNewTeam("duel");
      team.setColor(ChatColor.RED);
      team.addEntry(player1.getName());
      team.addEntry(player2.getName());
      player1.setScoreboard(board);
      player2.setScoreboard(board);
   }

   private void restoreTab(Player player) {
      for (Player online : Bukkit.getOnlinePlayers()) {
         player.showPlayer(DonutSMPCore.getInstance(), online);
      }
      Scoreboard previous = originalScoreboards.remove(player.getUniqueId());
      ScoreboardManager manager = Bukkit.getScoreboardManager();
      player.setScoreboard(previous != null ? previous : manager.getMainScoreboard());
   }

   public void onPlayerDeath(Player victim, Player killer) {
      oOKo0KKoOK duel = activeDuels.get(victim.getUniqueId());
      if (duel == null || duel.isEnded()) {
         return;
      }
      duel.endDuel(killer.getUniqueId(), victim.getUniqueId());
   }

   public void endDuelDraw(oOKo0KKoOK duel) {
      if (duel == null || duel.isEnded()) {
         return;
      }
      duel.cancelTimers();
      Player p1 = Bukkit.getPlayer(duel.getPlayer1());
      Player p2 = Bukkit.getPlayer(duel.getPlayer2());
      activeDuels.remove(duel.getPlayer1());
      activeDuels.remove(duel.getPlayer2());

      if (p1 != null && p1.isOnline()) {
         restorePlayer(p1, duel);
         p1.sendTitle(KoOKKo0K.color("&e&lDRAW!"), KoOKKo0K.color("&fTime's up - no winner."), 10, 60, 10);
      }
      if (p2 != null && p2.isOnline()) {
         restorePlayer(p2, duel);
         p2.sendTitle(KoOKKo0K.color("&e&lDRAW!"), KoOKKo0K.color("&fTime's up - no winner."), 10, 60, 10);
      }
      Ko0oOKoOK.getInstance().resetArena(duel.getArena());
   }

   public void forceLeave(Player player) {
      oOKo0KKoOK duel = activeDuels.get(player.getUniqueId());
      if (duel == null) {
         return;
      }

      UUID opponentId = duel.getOpponent(player.getUniqueId());
      Player opponent = opponentId == null ? null : Bukkit.getPlayer(opponentId);
      boolean ended = duel.isEnded();
      boolean leaverIsWinner = ended && player.getUniqueId().equals(duel.getWinner());

      if (leaverIsWinner) {
         duel.stopWinnerMusic(player);
      }
      duel.cancelTimers();

      activeDuels.remove(player.getUniqueId());
      if (opponentId != null) {
         activeDuels.remove(opponentId);
      }

      restorePlayer(player, duel);
      if (opponent != null && opponent.isOnline()) {
         restorePlayer(opponent, duel);
         if (!ended) {
            opponent.sendMessage(oOo0o0o0KoOK.get("duels.opponent-left", "#AAAAAAYour opponent left. You win!"));
         }
      }

      Ko0oOKoOK.getInstance().resetArena(duel.getArena());
   }

   private void restorePlayer(Player player, oOKo0KKoOK duel) {
      oOKoOoOK.getInstance().runAtEntity(player, () -> {
         restoreTab(player);
         DuelSafety.restoreOriginalInventory(player);

         Location old = duel.getOldLocation(player.getUniqueId());
         if (old != null) {
            oOKoOoOK.getInstance().teleportAsync(player, old);
         }

         GameMode mode = duel.getOldGameMode(player.getUniqueId());
         player.setGameMode(mode == null ? GameMode.SURVIVAL : mode);
         if (player.getGameMode() == GameMode.SPECTATOR) {
            player.setGameMode(GameMode.SURVIVAL);
         }
      });
   }

   public void handlePlayerQuit(Player player) {
      oOKo0KKoOK duel = activeDuels.get(player.getUniqueId());
      if (duel == null) {
         DuelSafety.discardSnapshot(player.getUniqueId());
         return;
      }

      UUID opponentId = duel.getOpponent(player.getUniqueId());
      Player opponent = opponentId == null ? null : Bukkit.getPlayer(opponentId);
      boolean ended = duel.isEnded();

      duel.cancelTimers();
      activeDuels.remove(player.getUniqueId());
      if (opponentId != null) {
         activeDuels.remove(opponentId);
      }

      DuelSafety.discardSnapshot(player.getUniqueId());
      if (opponent != null && opponent.isOnline()) {
         restorePlayer(opponent, duel);
         if (!ended) {
            opponent.sendMessage(oOo0o0o0KoOK.get("duels.opponent-disconnected", "#AAAAAAYour opponent disconnected. You win!"));
         }
      }
      Ko0oOKoOK.getInstance().resetArena(duel.getArena());
   }

   public void handlePlayerJoin(Player player) {
      oOKo0KKoOK duel = activeDuels.get(player.getUniqueId());
      if (duel == null) {
         return;
      }
      if (duel.isEnded() && player.getUniqueId().equals(duel.getLoser())) {
         forceLeave(player);
      }
   }

   public void shutdown() {
      Set<oOKoOo0KoOK> arenas = new HashSet<>();
      for (oOKo0KKoOK duel : new HashSet<>(activeDuels.values())) {
         duel.cancelTimers();
         arenas.add(duel.getArena());
         Player p1 = Bukkit.getPlayer(duel.getPlayer1());
         Player p2 = Bukkit.getPlayer(duel.getPlayer2());
         if (p1 != null) {
            restorePlayer(p1, duel);
         } else {
            DuelSafety.discardSnapshot(duel.getPlayer1());
         }
         if (p2 != null) {
            restorePlayer(p2, duel);
         } else {
            DuelSafety.discardSnapshot(duel.getPlayer2());
         }
      }
      activeDuels.clear();
      pendingRequests.clear();
      for (oOKoOo0KoOK arena : arenas) {
         Ko0oOKoOK.getInstance().resetArena(arena);
      }
   }
}
