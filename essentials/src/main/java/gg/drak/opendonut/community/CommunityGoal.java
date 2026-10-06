package gg.drak.opendonut.community;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.Getter;

/**
 * One community goal: its point rules, its lifecycle, and every player's score.
 *
 * <p>Rules map a target to points. A goal of one kind keys rules by the bare target
 * ({@code stone}, {@code zombie}) plus the catch-all {@code block}/{@code entity}; a
 * {@link CommunityGoalType#BOTH} goal prefixes specific targets with their kind
 * ({@code block:stone}, {@code entity:zombie}) so a block and a mob of the same name stay
 * separate. These keys match the 2.x rows, so imported goals read the same.
 *
 * <p>Mining keeps a per-player, per-block balance: placing a block takes one away (and its
 * points, while the balance is positive) and breaking adds one, only scoring once the
 * balance is above zero. Placing and re-breaking the same block therefore never scores.
 *
 * <p>Scores and balances changed since the last save are tracked, so the module writes
 * only those rows. Every method is synchronized; events arrive from any region thread.
 */
@Getter
public final class CommunityGoal {
    private final String id;
    private final CommunityGoalType type;
    private final long createdAt;
    private CommunityGoalStatus status;
    private long startedAt;
    private long endedAt;
    private long timedEndAt;

    @Getter(lombok.AccessLevel.NONE)
    private final Map<String, Long> rules = new HashMap<>();
    @Getter(lombok.AccessLevel.NONE)
    private final Map<UUID, Long> scores = new HashMap<>();
    @Getter(lombok.AccessLevel.NONE)
    private final Map<UUID, String> names = new HashMap<>();
    @Getter(lombok.AccessLevel.NONE)
    private final Map<BalanceKey, Long> balances = new HashMap<>();
    @Getter(lombok.AccessLevel.NONE)
    private final Set<UUID> dirtyScores = new HashSet<>();
    @Getter(lombok.AccessLevel.NONE)
    private final Set<BalanceKey> dirtyBalances = new HashSet<>();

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

    public synchronized CommunityGoalStatus getStatus() {
        return status;
    }

    public synchronized long getStartedAt() {
        return startedAt;
    }

    public synchronized long getEndedAt() {
        return endedAt;
    }

    public synchronized long getTimedEndAt() {
        return timedEndAt;
    }

    public synchronized boolean isRunning() {
        return status == CommunityGoalStatus.RUNNING;
    }

    // ---- rules --------------------------------------------------------------------------

    /**
     * Sets the points for a target of {@code activity}. The target is a lowercase block or
     * entity name, or the activity's catch-all key.
     */
    public synchronized boolean setRule(CommunityGoalType activity, String target, long points) {
        if (activity == null || !type.supports(activity) || points <= 0L) {
            return false;
        }
        String normalized = normalize(target);
        if (normalized.isEmpty()) {
            return false;
        }
        rules.put(ruleKey(activity, normalized), points);
        return true;
    }

    /** Stores a rule exactly as keyed, for loading saved goals. */
    public synchronized void loadRule(String key, long points) {
        if (key != null && !key.isBlank() && points > 0L) {
            rules.put(key.trim().toLowerCase(Locale.ROOT), points);
        }
    }

    /** Points a target of {@code activity} is worth: its own rule, else the catch-all, else 0. */
    public synchronized long pointValue(CommunityGoalType activity, String target) {
        if (activity == null || !type.supports(activity)) {
            return 0L;
        }
        String normalized = normalize(target);
        Long specific = rules.get(ruleKey(activity, normalized));
        if (specific != null) {
            return specific;
        }
        return rules.getOrDefault(activity.getTargetKey(), 0L);
    }

    public synchronized Map<String, Long> rules() {
        return Map.copyOf(rules);
    }

    /** Splits a stored rule key into its activity and target. */
    public Rule decode(String key) {
        if (type != CommunityGoalType.BOTH) {
            return new Rule(type, key);
        }
        int colon = key.indexOf(':');
        if (colon > 0 && colon < key.length() - 1) {
            CommunityGoalType activity = CommunityGoalType.parseActivity(key.substring(0, colon));
            if (activity != null) {
                return new Rule(activity, key.substring(colon + 1));
            }
        }
        return new Rule(key.equals(CommunityGoalType.MINING.getTargetKey()) ? CommunityGoalType.MINING : CommunityGoalType.KILLING, key);
    }

    private String ruleKey(CommunityGoalType activity, String target) {
        if (type != CommunityGoalType.BOTH || target.equals(activity.getTargetKey())) {
            return target;
        }
        return activity.getTargetKey() + ":" + target;
    }

    // ---- lifecycle ------------------------------------------------------------------------

    /** Starts a draft that has rules; a {@code timedEndAt} of 0 means no time limit. */
    public synchronized boolean start(long now, long timedEndAt) {
        if (status != CommunityGoalStatus.DRAFT || rules.isEmpty()) {
            return false;
        }
        if (timedEndAt < 0L || (timedEndAt > 0L && timedEndAt <= now)) {
            return false;
        }
        status = CommunityGoalStatus.RUNNING;
        startedAt = Math.max(0L, now);
        endedAt = 0L;
        this.timedEndAt = timedEndAt;
        return true;
    }

    public synchronized boolean finish(long now) {
        if (status != CommunityGoalStatus.RUNNING) {
            return false;
        }
        status = CommunityGoalStatus.FINISHED;
        endedAt = Math.max(0L, now);
        return true;
    }

    public synchronized boolean cancel(long now) {
        if (status != CommunityGoalStatus.DRAFT && status != CommunityGoalStatus.RUNNING) {
            return false;
        }
        status = CommunityGoalStatus.CANCELLED;
        endedAt = Math.max(0L, now);
        return true;
    }

    // ---- scoring ---------------------------------------------------------------------------

    public synchronized boolean addPoints(UUID uuid, String name, long points) {
        if (status != CommunityGoalStatus.RUNNING || uuid == null || points <= 0L) {
            return false;
        }
        change(uuid, name, points);
        return true;
    }

    public synchronized boolean recordBreak(UUID uuid, String name, String target, long points) {
        if (status != CommunityGoalStatus.RUNNING || uuid == null || points <= 0L) {
            return false;
        }
        BalanceKey key = new BalanceKey(uuid, normalize(target));
        long balance = saturatingAdd(balances.getOrDefault(key, 0L), 1L);
        balances.put(key, balance);
        dirtyBalances.add(key);
        if (balance > 0L) {
            change(uuid, name, points);
        }
        return true;
    }

    public synchronized boolean recordPlace(UUID uuid, String name, String target, long points) {
        if (status != CommunityGoalStatus.RUNNING || uuid == null || points <= 0L) {
            return false;
        }
        BalanceKey key = new BalanceKey(uuid, normalize(target));
        long before = balances.getOrDefault(key, 0L);
        balances.put(key, saturatingAdd(before, -1L));
        dirtyBalances.add(key);
        if (before > 0L) {
            change(uuid, name, -points);
        }
        return true;
    }

    private void change(UUID uuid, String name, long delta) {
        long current = scores.getOrDefault(uuid, 0L);
        long updated = delta > 0L ? saturatingAdd(current, delta) : Math.max(0L, current + delta);
        scores.put(uuid, updated);
        names.put(uuid, name == null || name.isBlank() ? "Unknown" : name);
        if (updated != current) {
            dirtyScores.add(uuid);
        }
    }

    public synchronized void loadScore(UUID uuid, String name, long points) {
        if (uuid != null) {
            scores.put(uuid, Math.max(0L, points));
            names.put(uuid, name == null || name.isBlank() ? "Unknown" : name);
        }
    }

    public synchronized void loadBalance(UUID uuid, String target, long balance) {
        if (uuid != null && target != null && !target.isBlank()) {
            balances.put(new BalanceKey(uuid, normalize(target)), balance);
        }
    }

    public synchronized long score(UUID uuid) {
        return scores.getOrDefault(uuid, 0L);
    }

    /** Players with points, highest first; ties break by name. */
    public synchronized List<Score> leaderboard(int limit) {
        List<Score> rows = new ArrayList<>();
        scores.forEach((uuid, points) -> {
            if (points > 0L) {
                rows.add(new Score(uuid, names.getOrDefault(uuid, "Unknown"), points));
            }
        });
        rows.sort(Comparator.comparingLong(Score::points).reversed()
                .thenComparing(Score::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(score -> score.uuid().toString()));
        return rows.size() > limit ? List.copyOf(rows.subList(0, Math.max(0, limit))) : rows;
    }

    /** Forgets a player's score and mining balances; true when there was anything to forget. */
    public synchronized boolean forget(UUID uuid) {
        boolean had = scores.remove(uuid) != null;
        names.remove(uuid);
        dirtyScores.remove(uuid);
        had |= balances.keySet().removeIf(key -> key.uuid().equals(uuid));
        dirtyBalances.removeIf(key -> key.uuid().equals(uuid));
        return had;
    }

    // ---- persistence ------------------------------------------------------------------------

    /** Scores changed since the last drain, as their current values. */
    public synchronized List<Score> drainScores() {
        List<Score> out = new ArrayList<>(dirtyScores.size());
        for (UUID uuid : dirtyScores) {
            out.add(new Score(uuid, names.getOrDefault(uuid, "Unknown"), scores.getOrDefault(uuid, 0L)));
        }
        dirtyScores.clear();
        return out;
    }

    /** Mining balances changed since the last drain, as their current values. */
    public synchronized Map<BalanceKey, Long> drainBalances() {
        Map<BalanceKey, Long> out = new HashMap<>();
        for (BalanceKey key : dirtyBalances) {
            out.put(key, balances.getOrDefault(key, 0L));
        }
        dirtyBalances.clear();
        return out;
    }

    /** Marks rows dirty again after a failed save, so the next flush retries them. */
    public synchronized void requeue(List<Score> failedScores, Map<BalanceKey, Long> failedBalances) {
        failedScores.forEach(score -> dirtyScores.add(score.uuid()));
        dirtyBalances.addAll(failedBalances.keySet());
    }

    private static String normalize(String target) {
        if (target == null) {
            return "";
        }
        String out = target.trim().toLowerCase(Locale.ROOT);
        return out.startsWith("minecraft:") ? out.substring("minecraft:".length()) : out;
    }

    private static long saturatingAdd(long left, long right) {
        long sum = left + right;
        if (((left ^ sum) & (right ^ sum)) < 0) {
            return right > 0 ? Long.MAX_VALUE : Long.MIN_VALUE;
        }
        return sum;
    }

    public record Score(UUID uuid, String name, long points) {
    }

    public record BalanceKey(UUID uuid, String target) {
    }

    public record Rule(CommunityGoalType activity, String target) {
    }
}
