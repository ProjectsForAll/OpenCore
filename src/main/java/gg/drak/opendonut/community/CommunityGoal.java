package gg.drak.opendonut.community;

import gg.drak.opendonut.leaderboards.gui.LeaderboardEntry;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** In-memory definition and score cache for one community goal. */
public final class CommunityGoal {
   private final String id;
   private final CommunityGoalType type;
   private final long createdAt;
   private final Map<String, Long> pointRules = new HashMap<>();
   private final Map<UUID, Long> scores = new HashMap<>();
   private final Map<UUID, String> playerNames = new HashMap<>();
   private final Map<UUID, ScoreDelta> pendingDeltas = new HashMap<>();
   private final Map<MiningBalanceKey, Long> miningBalances = new HashMap<>();
   private final Map<MiningBalanceKey, Long> pendingMiningBalanceSaves = new HashMap<>();
   private final Object scoreLock = new Object();
   private volatile CommunityGoalStatus status;
   private volatile long startedAt;
   private volatile long endedAt;
   private volatile long timedEndAt;

   public CommunityGoal(String id, CommunityGoalType type, CommunityGoalStatus status, long createdAt,
                        long startedAt, long endedAt) {
      this(id, type, status, createdAt, startedAt, endedAt, 0L);
   }

   public CommunityGoal(String id, CommunityGoalType type, CommunityGoalStatus status, long createdAt,
                        long startedAt, long endedAt, long timedEndAt) {
      this.id = id;
      this.type = type;
      this.status = status;
      this.createdAt = Math.max(0L, createdAt);
      this.startedAt = Math.max(0L, startedAt);
      this.endedAt = Math.max(0L, endedAt);
      this.timedEndAt = Math.max(0L, timedEndAt);
   }

   public String id() {
      return this.id;
   }

   public CommunityGoalType type() {
      return this.type;
   }

   public CommunityGoalStatus status() {
      return this.status;
   }

   public long createdAt() {
      return this.createdAt;
   }

   public long startedAt() {
      return this.startedAt;
   }

   public long endedAt() {
      return this.endedAt;
   }

   public long timedEndAt() {
      return this.timedEndAt;
   }

   public boolean isRunning() {
      return this.status == CommunityGoalStatus.RUNNING;
   }

   public synchronized boolean setPointRule(String targetKey, long points) {
      if (targetKey == null || points <= 0L) {
         return false;
      }
      String normalizedTarget = targetKey.trim().toLowerCase(Locale.ROOT);
      if (normalizedTarget.isBlank()) {
         return false;
      }
      if ((normalizedTarget.equals("block") || normalizedTarget.equals("entity"))
         && this.type != CommunityGoalType.BOTH && !this.type.targetKey().equals(normalizedTarget)) {
         return false;
      }
      this.pointRules.put(normalizedTarget, points);
      return true;
   }

   public synchronized boolean setPointRule(CommunityGoalType activity, String targetKey, long points) {
      if (activity == null || !this.type.supports(activity) || targetKey == null || points <= 0L) {
         return false;
      }
      String normalizedTarget = targetKey.trim().toLowerCase(Locale.ROOT);
      if (normalizedTarget.isBlank()) {
         return false;
      }
      String storedKey = storedRuleKey(activity, normalizedTarget);
      this.pointRules.put(storedKey, points);
      return true;
   }

   public synchronized long pointValue(String targetKey) {
      String normalizedTarget = targetKey == null ? "" : targetKey.trim().toLowerCase(Locale.ROOT);
      Long specificPoints = this.pointRules.get(normalizedTarget);
      if (specificPoints != null) {
         return specificPoints;
      }
      return this.pointRules.getOrDefault(this.type.targetKey(), 0L);
   }

   public synchronized long pointValue(CommunityGoalType activity, String targetKey) {
      if (activity == null || !this.type.supports(activity)) {
         return 0L;
      }
      String normalizedTarget = targetKey == null ? "" : targetKey.trim().toLowerCase(Locale.ROOT);
      Long specificPoints = this.pointRules.get(storedRuleKey(activity, normalizedTarget));
      if (specificPoints != null) {
         return specificPoints;
      }
      if (this.type == CommunityGoalType.BOTH) {
         Long legacySpecificPoints = this.pointRules.get(normalizedTarget);
         if (legacySpecificPoints != null) {
            return legacySpecificPoints;
         }
      }
      return this.pointRules.getOrDefault(activity.targetKey(), 0L);
   }

   public synchronized boolean hasPointRules() {
      return !this.pointRules.isEmpty();
   }

   public synchronized Map<String, Long> pointRulesSnapshot() {
      return Map.copyOf(this.pointRules);
   }

   public synchronized boolean start(long now) {
      return this.start(now, 0L);
   }

   public synchronized boolean start(long now, long timedEndAt) {
      if (this.status != CommunityGoalStatus.DRAFT || !this.hasPointRules()) {
         return false;
      }
      if (timedEndAt < 0L || (timedEndAt > 0L && timedEndAt <= now)) {
         return false;
      }
      this.status = CommunityGoalStatus.RUNNING;
      this.startedAt = Math.max(0L, now);
      this.endedAt = 0L;
      this.timedEndAt = Math.max(0L, timedEndAt);
      return true;
   }

   public synchronized boolean finish(long now) {
      if (this.status != CommunityGoalStatus.RUNNING) {
         return false;
      }
      this.status = CommunityGoalStatus.FINISHED;
      this.endedAt = Math.max(0L, now);
      return true;
   }

   public synchronized boolean cancel(long now) {
      if (this.status != CommunityGoalStatus.DRAFT && this.status != CommunityGoalStatus.RUNNING) {
         return false;
      }
      this.status = CommunityGoalStatus.CANCELLED;
      this.endedAt = Math.max(0L, now);
      return true;
   }

   public boolean addPoints(UUID uuid, String playerName, long points) {
      return this.changePoints(uuid, playerName, points);
   }

   public boolean removePoints(UUID uuid, String playerName, long points) {
      if (points <= 0L || points == Long.MIN_VALUE) {
         return false;
      }
      return this.changePoints(uuid, playerName, -points);
   }

   public boolean recordMiningBreak(UUID uuid, String playerName, String targetKey, long points) {
      if (!this.isRunning() || uuid == null || targetKey == null || points <= 0L) {
         return false;
      }
      String normalizedTarget = targetKey.trim().toLowerCase(Locale.ROOT);
      if (normalizedTarget.isBlank()) {
         return false;
      }
      synchronized (this.scoreLock) {
         MiningBalanceKey key = new MiningBalanceKey(uuid, normalizedTarget);
         long currentBalance = this.miningBalances.getOrDefault(key, 0L);
         long updatedBalance = saturatingAdd(currentBalance, 1L);
         this.miningBalances.put(key, updatedBalance);
         this.pendingMiningBalanceSaves.put(key, updatedBalance);
         if (updatedBalance <= 0L) {
            return true;
         }
         return this.changePointsLocked(uuid, playerName, points);
      }
   }

   public boolean recordMiningPlace(UUID uuid, String playerName, String targetKey, long points) {
      if (!this.isRunning() || uuid == null || targetKey == null || points <= 0L) {
         return false;
      }
      String normalizedTarget = targetKey.trim().toLowerCase(Locale.ROOT);
      if (normalizedTarget.isBlank()) {
         return false;
      }
      synchronized (this.scoreLock) {
         MiningBalanceKey key = new MiningBalanceKey(uuid, normalizedTarget);
         long currentBalance = this.miningBalances.getOrDefault(key, 0L);
         long updatedBalance = saturatingAdd(currentBalance, -1L);
         this.miningBalances.put(key, updatedBalance);
         this.pendingMiningBalanceSaves.put(key, updatedBalance);
         if (currentBalance <= 0L) {
            return true;
         }
         return this.changePointsLocked(uuid, playerName, -points);
      }
   }

   public void loadScore(UUID uuid, String playerName, long points) {
      if (uuid == null) {
         return;
      }
      synchronized (this.scoreLock) {
         this.scores.put(uuid, Math.max(0L, points));
         this.playerNames.put(uuid, safeName(playerName));
      }
   }

   public void loadMiningBalance(UUID uuid, String targetKey, long balance) {
      if (uuid == null || targetKey == null || targetKey.isBlank()) {
         return;
      }
      synchronized (this.scoreLock) {
         this.miningBalances.put(
            new MiningBalanceKey(uuid, targetKey.trim().toLowerCase(Locale.ROOT)), balance
         );
      }
   }

   public List<LeaderboardEntry> leaderboard(int limit) {
      if (limit <= 0) {
         return List.of();
      }
      List<ScoreRow> rows = new ArrayList<>();
      synchronized (this.scoreLock) {
         for (Map.Entry<UUID, Long> entry : this.scores.entrySet()) {
            if (entry.getValue() == null || entry.getValue() <= 0L) {
               continue;
            }
            rows.add(new ScoreRow(
               entry.getKey(),
               this.playerNames.getOrDefault(entry.getKey(), "Unknown"),
               entry.getValue()
            ));
         }
      }
      rows.sort(
         Comparator.comparingLong(ScoreRow::points).reversed()
            .thenComparing(ScoreRow::name, String.CASE_INSENSITIVE_ORDER)
            .thenComparing(row -> row.uuid().toString())
      );
      int count = Math.min(limit, rows.size());
      ArrayList<LeaderboardEntry> result = new ArrayList<>(count);
      for (int index = 0; index < count; index++) {
         ScoreRow row = rows.get(index);
         result.add(LeaderboardEntry.of(index + 1, row.uuid(), row.name(), row.points()));
      }
      return result;
   }

   public Map<UUID, ScoreDelta> drainPendingDeltas() {
      synchronized (this.scoreLock) {
         if (this.pendingDeltas.isEmpty()) {
            return Map.of();
         }
         Map<UUID, ScoreDelta> copy = new HashMap<>(this.pendingDeltas);
         this.pendingDeltas.clear();
         return copy;
      }
   }

   public Map<MiningBalanceKey, Long> drainPendingMiningBalances() {
      synchronized (this.scoreLock) {
         if (this.pendingMiningBalanceSaves.isEmpty()) {
            return Map.of();
         }
         Map<MiningBalanceKey, Long> copy = new HashMap<>(this.pendingMiningBalanceSaves);
         this.pendingMiningBalanceSaves.clear();
         return copy;
      }
   }

   public void requeuePendingMiningBalances(Map<MiningBalanceKey, Long> balances) {
      if (balances == null || balances.isEmpty()) {
         return;
      }
      synchronized (this.scoreLock) {
         this.pendingMiningBalanceSaves.putAll(balances);
      }
   }

   public void requeuePendingDeltas(Map<UUID, ScoreDelta> deltas) {
      if (deltas == null || deltas.isEmpty()) {
         return;
      }
      synchronized (this.scoreLock) {
         for (Map.Entry<UUID, ScoreDelta> entry : deltas.entrySet()) {
            ScoreDelta existing = this.pendingDeltas.get(entry.getKey());
            ScoreDelta added = entry.getValue();
            long points = existing == null ? added.points() : saturatingAdd(existing.points(), added.points());
            this.pendingDeltas.put(entry.getKey(), new ScoreDelta(added.playerName(), points));
         }
      }
   }

   public GoalSnapshot snapshot() {
      return new GoalSnapshot(
         this.id, this.type, this.status, this.createdAt, this.startedAt, this.endedAt, this.timedEndAt
      );
   }

   private static long saturatingAdd(long left, long right) {
      if (right > 0L && left > Long.MAX_VALUE - right) {
         return Long.MAX_VALUE;
      }
      if (right < 0L && left < Long.MIN_VALUE - right) {
         return Long.MIN_VALUE;
      }
      return left + right;
   }

   private String storedRuleKey(CommunityGoalType activity, String targetKey) {
      if (this.type != CommunityGoalType.BOTH || targetKey.equals(activity.targetKey())) {
         return targetKey;
      }
      return activity.targetKey() + ":" + targetKey;
   }

   private boolean changePoints(UUID uuid, String playerName, long delta) {
      if (!this.isRunning() || uuid == null || delta == 0L) {
         return false;
      }
      synchronized (this.scoreLock) {
         return this.changePointsLocked(uuid, playerName, delta);
      }
   }

   private boolean changePointsLocked(UUID uuid, String playerName, long delta) {
      long current = this.scores.getOrDefault(uuid, 0L);
      long updated = saturatingScoreAdd(current, delta);
      this.scores.put(uuid, updated);
      this.playerNames.put(uuid, safeName(playerName));
      long actualDelta = updated - current;
      if (actualDelta != 0L) {
         ScoreDelta previous = this.pendingDeltas.get(uuid);
         long pending = previous == null ? 0L : previous.points();
         this.pendingDeltas.put(
            uuid,
            new ScoreDelta(safeName(playerName), saturatingAdd(pending, actualDelta))
         );
      }
      return true;
   }

   private static long saturatingScoreAdd(long left, long right) {
      if (right > 0L && Long.MAX_VALUE - left < right) {
         return Long.MAX_VALUE;
      }
      if (right < 0L && left + right < 0L) {
         return 0L;
      }
      return left + right;
   }

   private static String safeName(String name) {
      return name == null || name.isBlank() ? "Unknown" : name;
   }

   public record GoalSnapshot(String id, CommunityGoalType type, CommunityGoalStatus status,
                              long createdAt, long startedAt, long endedAt, long timedEndAt) {
   }

   public record ScoreDelta(String playerName, long points) {
   }

   public record MiningBalanceKey(UUID uuid, String targetKey) {
   }

   private record ScoreRow(UUID uuid, String name, long points) {
   }
}
