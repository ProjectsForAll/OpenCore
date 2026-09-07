package gg.drak.opendonut.community;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.leaderboards.gui.LeaderboardEntry;
import gg.drak.opendonut.util.LegacyColors;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class CommunityGoalsService {
   private static final long FLUSH_PERIOD_TICKS = 100L;
   private static final String ID_PATTERN = "[a-z0-9_-]{1,32}";
   private static CommunityGoalsService instance;

   private final JavaPlugin plugin;
   private final CommunityGoalsRepository repository;
   private final ConcurrentHashMap<String, CommunityGoal> goals = new ConcurrentHashMap<>();
   private final ConcurrentHashMap<String, Boolean> pendingGoalSaves = new ConcurrentHashMap<>();
   private final ExecutorService persistenceExecutor;
   private final BukkitTask flushTask;
   private final BukkitTask expirationTask;
   private volatile boolean closed;

   public CommunityGoalsService(JavaPlugin plugin, CommunityGoalsRepository repository) {
      this.plugin = plugin;
      this.repository = repository;
      AtomicInteger threadNumber = new AtomicInteger();
      ThreadFactory factory = runnable -> {
         Thread thread = new Thread(runnable, "opendonut-community-goals-" + threadNumber.incrementAndGet());
         thread.setDaemon(true);
         return thread;
      };
      this.persistenceExecutor = Executors.newSingleThreadExecutor(factory);
      this.load();
      this.flushTask = Bukkit.getScheduler().runTaskTimerAsynchronously(
         plugin,
         () -> this.enqueue(this::flushPendingNow),
         FLUSH_PERIOD_TICKS,
         FLUSH_PERIOD_TICKS
      );
      this.expirationTask = Bukkit.getScheduler().runTaskTimer(
         plugin,
         this::expireTimedGoals,
         20L,
         FLUSH_PERIOD_TICKS
      );
      instance = this;
   }

   public static CommunityGoalsService getInstance() {
      return instance;
   }

   public static void clearInstance() {
      instance = null;
   }

   private void load() {
      for (CommunityGoal.GoalSnapshot snapshot : this.repository.loadGoals()) {
         if (snapshot.id() == null || snapshot.type() == null || snapshot.status() == null) {
            continue;
         }
         CommunityGoal goal = new CommunityGoal(
            snapshot.id(), snapshot.type(), snapshot.status(), snapshot.createdAt(), snapshot.startedAt(), snapshot.endedAt(),
            snapshot.timedEndAt()
         );
         for (Map.Entry<String, Long> rule : this.repository.loadRules(snapshot.id()).entrySet()) {
            goal.setPointRule(rule.getKey(), rule.getValue());
         }
         for (CommunityGoalsRepository.StoredMiningBalance balance : this.repository.loadMiningBalances(snapshot.id())) {
            goal.loadMiningBalance(balance.uuid(), balance.targetKey(), balance.balance());
         }
         for (CommunityGoalsRepository.StoredScore score : this.repository.loadScores(snapshot.id())) {
            goal.loadScore(score.uuid(), score.playerName(), score.points());
         }
         this.goals.put(snapshot.id(), goal);
      }
   }

   public CommunityGoal get(String rawId) {
      String id = normalizeId(rawId);
      return id == null ? null : this.goals.get(id);
   }

   public List<CommunityGoal> allGoals() {
      return List.copyOf(this.goals.values());
   }

   public List<CommunityGoal> runningGoals(CommunityGoalType type) {
      ArrayList<CommunityGoal> running = new ArrayList<>();
      for (CommunityGoal goal : this.goals.values()) {
         if (goal.isRunning() && (type == null || goal.type().supports(type))) {
            running.add(goal);
         }
      }
      return running;
   }

   public List<LeaderboardEntry> leaderboard(String rawId, int limit) {
      CommunityGoal goal = this.get(rawId);
      return goal == null || goal.status() == CommunityGoalStatus.CANCELLED
         ? List.of()
         : goal.leaderboard(limit);
   }

   public ActionResult create(String rawId, CommunityGoalType type) {
      String id = normalizeId(rawId);
      if (id == null) {
         return ActionResult.fail("#FF5555Goal IDs must be 1-32 characters using lowercase letters, numbers, _ or -.");
      }
      if (type == null) {
         return ActionResult.fail("#FF5555Goal type must be MINING, KILLING, or BOTH.");
      }
      CommunityGoal goal = new CommunityGoal(id, type, CommunityGoalStatus.DRAFT, System.currentTimeMillis(), 0L, 0L);
      if (this.goals.putIfAbsent(id, goal) != null) {
         return ActionResult.fail("#FF5555A community goal with that ID already exists.");
      }
      this.markGoalDirty(goal);
      return ActionResult.ok("#00FC88Created #FFFFFF" + id + " #00FC88(" + type.name() + "). Set its points, then start it.");
   }

   public ActionResult setPoints(String rawId, String targetKey, long points) {
      return this.setPoints(rawId, null, targetKey, points);
   }

   public ActionResult setPoints(String rawId, String rawCategory, String rawTargetKey, long points) {
      CommunityGoal goal = this.get(rawId);
      if (goal == null) {
         return ActionResult.fail("#FF5555That community goal does not exist.");
      }
      if (goal.status() != CommunityGoalStatus.DRAFT) {
         return ActionResult.fail("#FF5555Only draft community goals can be configured.");
      }
      CommunityGoalType activity;
      if (rawCategory == null || rawCategory.isBlank()) {
         if (goal.type() == CommunityGoalType.BOTH) {
            return ActionResult.fail("#FF5555Combined goals require a mining or killing category.");
         }
         activity = goal.type();
      } else {
         activity = CommunityGoalType.parseSetupCategory(rawCategory);
      }
      if (activity == null || !goal.type().supports(activity)) {
         return ActionResult.fail(
            "#FF5555This goal is " + goal.type().name() + "; configure a supported mining or killing target."
         );
      }
      if (points <= 0L) {
         return ActionResult.fail("#FF5555Point amount must be greater than zero.");
      }
      String normalizedTarget = normalizeTarget(rawTargetKey);
      if (!isValidTarget(activity, normalizedTarget)) {
         return ActionResult.fail("#FF5555That is not a valid " + activity.targetKey() + " target.");
      }
      if (!goal.setPointRule(activity, normalizedTarget, points)) {
         return ActionResult.fail("#FF5555That target cannot be configured for this goal.");
      }
      this.markGoalDirty(goal);
      return ActionResult.ok(
         "#00FC88Set #FFFFFF" + points + " #00FC88point(s) per " + displayTarget(normalizedTarget, activity)
            + " for #FFFFFF" + goal.id() + "#00FC88."
      );
   }

   public ActionResult start(String rawId) {
      CommunityGoal goal = this.get(rawId);
      if (goal == null) {
         return ActionResult.fail("#FF5555That community goal does not exist.");
      }
      if (!goal.start(System.currentTimeMillis())) {
         if (goal.status() != CommunityGoalStatus.DRAFT) {
            return ActionResult.fail("#FF5555Only draft community goals can be started.");
         }
         return ActionResult.fail("#FF5555Configure at least one " + goal.type().targetLabel() + " target before starting this goal.");
      }
      this.markGoalDirty(goal);
      return ActionResult.ok("#00FC88Started community goal #FFFFFF" + goal.id() + "#00FC88.");
   }

   public ActionResult timedStart(String rawId, String rawDuration) {
      long durationMillis = parseDurationMillis(rawDuration);
      if (durationMillis <= 0L) {
         return ActionResult.fail("#FF5555Duration must be a positive number followed by s, m, h, d, or w (for example, 10d).");
      }

      CommunityGoal goal = this.get(rawId);
      if (goal == null) {
         return ActionResult.fail("#FF5555That community goal does not exist.");
      }
      if (goal.status() != CommunityGoalStatus.DRAFT) {
         return ActionResult.fail("#FF5555Only draft community goals can be started.");
      }

      long now = System.currentTimeMillis();
      long endAt;
      try {
         endAt = Math.addExact(now, durationMillis);
      } catch (ArithmeticException exception) {
         return ActionResult.fail("#FF5555That duration is too long.");
      }
      if (!goal.start(now, endAt)) {
         return ActionResult.fail("#FF5555Configure at least one " + goal.type().targetLabel() + " target before starting this goal.");
      }
      this.markGoalDirty(goal);
      return ActionResult.ok("#00FC88Started timed community goal #FFFFFF" + goal.id()
         + "#00FC88. It ends at #FFFFFF" + formatDateTime(endAt) + "#00FC88.");
   }

   public ActionResult finish(String rawId) {
      CommunityGoal goal = this.get(rawId);
      if (goal == null) {
         return ActionResult.fail("#FF5555That community goal does not exist.");
      }
      if (!goal.finish(System.currentTimeMillis())) {
         return ActionResult.fail("#FF5555Only running community goals can be finished.");
      }
      this.markGoalDirty(goal);
      this.persistGoalAndScoresAsync(goal);
      this.broadcast("#00FC88Community goal #FFFFFF" + goal.id() + " #00FC88has finished! View the final leaderboard with "
         + "#FFFFFF/community leaderboard " + goal.id() + "#00FC88.");
      return ActionResult.ok("#00FC88Finished community goal #FFFFFF" + goal.id() + "#00FC88.");
   }

   public ActionResult cancel(String rawId) {
      CommunityGoal goal = this.get(rawId);
      if (goal == null) {
         return ActionResult.fail("#FF5555That community goal does not exist.");
      }
      if (!goal.cancel(System.currentTimeMillis())) {
         return ActionResult.fail("#FF5555Only draft or running community goals can be cancelled.");
      }
      this.markGoalDirty(goal);
      this.persistGoalAndScoresAsync(goal);
      this.broadcast("#FFAA00Community goal #FFFFFF" + goal.id() + " #FFAA00has been cancelled.");
      return ActionResult.ok("#FFAA00Cancelled community goal #FFFFFF" + goal.id() + "#FFAA00.");
   }

   public ActionResult announce(String rawId, String rawMessage) {
      if (this.get(rawId) == null) {
         return ActionResult.fail("#FF5555That community goal does not exist.");
      }
      if (rawMessage == null || rawMessage.isBlank()) {
         return ActionResult.fail("#FF5555Announcement message cannot be empty.");
      }

      String message = rawMessage.replace("\\n", "\n");
      String[] lines = message.split("\\R", -1);
      for (String line : lines) {
         Bukkit.broadcastMessage(LegacyColors.color(line));
      }
      return ActionResult.ok("#00FC88Announcement sent for #FFFFFF" + this.get(rawId).id() + "#00FC88.");
   }

   public void recordBlock(Player player) {
      if (!isCountablePlayer(player)) {
         return;
      }
      this.recordPoints(CommunityGoalType.MINING, CommunityGoalType.MINING.targetKey(), player);
   }

   public void recordBlock(Player player, String materialName) {
      if (!isCountablePlayer(player)) {
         return;
      }
      this.recordPoints(CommunityGoalType.MINING, materialName, player);
   }

   public void recordBlockPlace(Player player, String materialName) {
      if (!isCountablePlayer(player)) {
         return;
      }
      String normalizedTarget = normalizeTarget(materialName);
      for (CommunityGoal goal : this.runningGoals(CommunityGoalType.MINING)) {
         long points = goal.pointValue(CommunityGoalType.MINING, normalizedTarget);
         if (points > 0L) {
            goal.recordMiningPlace(player.getUniqueId(), player.getName(), normalizedTarget, points);
         }
      }
   }

   public void recordKill(Player player) {
      if (!isCountablePlayer(player)) {
         return;
      }
      this.recordPoints(CommunityGoalType.KILLING, CommunityGoalType.KILLING.targetKey(), player);
   }

   public void recordKill(Player player, String entityName) {
      if (!isCountablePlayer(player)) {
         return;
      }
      this.recordPoints(CommunityGoalType.KILLING, entityName, player);
   }

   private void recordPoints(CommunityGoalType type, String targetKey, Player player) {
      String normalizedTarget = normalizeTarget(targetKey);
      for (CommunityGoal goal : this.runningGoals(type)) {
         long points = goal.pointValue(type, normalizedTarget);
         if (points > 0L) {
            if (type == CommunityGoalType.MINING) {
               goal.recordMiningBreak(player.getUniqueId(), player.getName(), normalizedTarget, points);
            } else {
               goal.addPoints(player.getUniqueId(), player.getName(), points);
            }
         }
      }
   }

   private static String normalizeTarget(String rawTarget) {
      if (rawTarget == null) {
         return "";
      }
      String normalized = rawTarget.trim().toLowerCase(Locale.ROOT);
      return normalized.startsWith("minecraft:") ? normalized.substring("minecraft:".length()) : normalized;
   }

   private static boolean isValidTarget(CommunityGoalType type, String targetKey) {
      if (targetKey.equals(type.targetKey())) {
         return true;
      }
      if (type == CommunityGoalType.MINING) {
         Material material = Material.matchMaterial(targetKey);
         return material != null && material.isBlock() && !material.isAir();
      }
      try {
         EntityType entityType = EntityType.valueOf(targetKey.toUpperCase(Locale.ROOT));
         return entityType.isAlive();
      } catch (IllegalArgumentException ignored) {
         return false;
      }
   }

   private static String displayTarget(String targetKey, CommunityGoalType type) {
      return targetKey.equals(type.targetKey()) ? "all " + type.targetLabel() : targetKey.toUpperCase(Locale.ROOT);
   }

   private void persistGoalAndScoresAsync(CommunityGoal goal) {
      this.enqueue(() -> {
         this.flushMiningBalancesNow(goal);
         this.flushGoalScoresNow(goal);
         this.saveGoalNow(goal);
      });
   }

   private void markGoalDirty(CommunityGoal goal) {
      if (goal != null) {
         this.pendingGoalSaves.put(goal.id(), Boolean.TRUE);
         this.enqueue(() -> this.saveGoalNow(goal));
      }
   }

   private void flushPendingNow() {
      for (CommunityGoal goal : this.goals.values()) {
         this.flushMiningBalancesNow(goal);
         this.flushGoalScoresNow(goal);
         if (this.pendingGoalSaves.containsKey(goal.id())) {
            this.saveGoalNow(goal);
         }
      }
   }

   private void flushGoalScoresNow(CommunityGoal goal) {
      Map<UUID, CommunityGoal.ScoreDelta> deltas = goal.drainPendingDeltas();
      if (!deltas.isEmpty() && !this.repository.saveScoreDeltas(goal.id(), deltas)) {
         goal.requeuePendingDeltas(deltas);
      }
   }

   private void flushMiningBalancesNow(CommunityGoal goal) {
      Map<CommunityGoal.MiningBalanceKey, Long> balances = goal.drainPendingMiningBalances();
      if (!balances.isEmpty() && !this.repository.saveMiningBalances(goal.id(), balances)) {
         goal.requeuePendingMiningBalances(balances);
      }
   }

   private void saveGoalNow(CommunityGoal goal) {
      if (this.repository.saveGoal(goal.snapshot())) {
         boolean rulesSaved = true;
         for (Map.Entry<String, Long> rule : goal.pointRulesSnapshot().entrySet()) {
            rulesSaved &= this.repository.saveRule(goal.id(), rule.getKey(), rule.getValue());
         }
         if (rulesSaved) {
            this.pendingGoalSaves.remove(goal.id());
         }
      }
   }

   private void enqueue(Runnable task) {
      if (task == null || this.closed || this.persistenceExecutor.isShutdown()) {
         return;
      }
      this.persistenceExecutor.execute(task);
   }

   public void shutdown() {
      if (this.closed) {
         return;
      }
      this.closed = true;
      this.flushTask.cancel();
      this.expirationTask.cancel();
      try {
         this.persistenceExecutor.submit(() -> {
            for (CommunityGoal goal : this.goals.values()) {
               this.flushMiningBalancesNow(goal);
               this.flushGoalScoresNow(goal);
               this.saveGoalNow(goal);
            }
         }).get(5L, TimeUnit.SECONDS);
      } catch (Exception exception) {
         this.plugin.getLogger().warning("[CommunityGoals] Failed to flush on shutdown: " + exception.getMessage());
      } finally {
         this.persistenceExecutor.shutdownNow();
      }
   }

   private void broadcast(String message) {
      Bukkit.broadcastMessage(LegacyColors.color(message));
   }

   private void expireTimedGoals() {
      long now = System.currentTimeMillis();
      for (CommunityGoal goal : this.goals.values()) {
         if (goal.isRunning() && goal.timedEndAt() > 0L && now >= goal.timedEndAt()) {
            this.finish(goal.id());
         }
      }
   }

   public static String formatDateTime(long timestamp) {
      if (timestamp <= 0L) {
         return "Not set";
      }
      return java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z")
         .withZone(java.time.ZoneId.systemDefault())
         .format(java.time.Instant.ofEpochMilli(timestamp));
   }

   static long parseDurationMillis(String rawDuration) {
      if (rawDuration == null) {
         return 0L;
      }
      String value = rawDuration.trim().toLowerCase(Locale.ROOT);
      if (value.length() < 2) {
         return 0L;
      }

      char unit = value.charAt(value.length() - 1);
      long multiplier = switch (unit) {
         case 's' -> 1_000L;
         case 'm' -> 60_000L;
         case 'h' -> 3_600_000L;
         case 'd' -> 86_400_000L;
         case 'w' -> 604_800_000L;
         default -> 0L;
      };
      if (multiplier == 0L) {
         return 0L;
      }
      try {
         long amount = Long.parseLong(value.substring(0, value.length() - 1));
         return amount <= 0L ? 0L : Math.multiplyExact(amount, multiplier);
      } catch (ArithmeticException | NumberFormatException exception) {
         return 0L;
      }
   }

   private static boolean isCountablePlayer(Player player) {
      if (player == null || !player.isOnline()) {
         return false;
      }
      GameMode gameMode = player.getGameMode();
      return gameMode != GameMode.CREATIVE && gameMode != GameMode.SPECTATOR;
   }

   public static String normalizeId(String rawId) {
      if (rawId == null) {
         return null;
      }
      String id = rawId.trim().toLowerCase(Locale.ROOT);
      return id.matches(ID_PATTERN) ? id : null;
   }

   public record ActionResult(boolean success, String message) {
      public static ActionResult ok(String message) {
         return new ActionResult(true, message);
      }

      public static ActionResult fail(String message) {
         return new ActionResult(false, message);
      }
   }
}
