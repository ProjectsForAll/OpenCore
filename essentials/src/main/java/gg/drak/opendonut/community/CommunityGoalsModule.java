package gg.drak.opendonut.community;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.database.Database;
import gg.drak.opendonut.integration.Integrations;
import gg.drak.opendonut.util.Text;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDeathEvent;

/**
 * Community goals: server-wide contests where staff set how many points each block broken
 * or entity killed is worth, and players race up the goal's leaderboard while it runs.
 *
 * <p>A goal is created as a draft, given point rules, then started (optionally with an end
 * time, after which it finishes by itself). Players in creative or spectator never score.
 * Goals and scores live in memory; changed scores and mining balances are written every
 * five seconds and on shutdown.
 */
public final class CommunityGoalsModule implements Module, Listener {
    public static final String ADMIN_PERMISSION = "donutsmpcore.community.admin";
    private static final String ID_PATTERN = "[a-z0-9_-]{1,32}";
    private static final long FLUSH_TICKS = 100L;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm z")
            .withZone(ZoneId.systemDefault());

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final Map<String, CommunityGoal> goals = new ConcurrentHashMap<>();
    private String goalTable;
    private String ruleTable;
    private String scoreTable;
    private String balanceTable;
    private MyScheduledTask flushTask;
    private MyScheduledTask expiryTask;

    @Override
    public void enable() {
        Database db = plugin.getDatabase();
        goalTable = db.table("community_goals");
        ruleTable = db.table("community_goal_rules");
        scoreTable = db.table("community_goal_scores");
        balanceTable = db.table("community_goal_balances");
        db.schema(
                "CREATE TABLE IF NOT EXISTS " + goalTable + " (goal_id VARCHAR(32) NOT NULL PRIMARY KEY, "
                        + "goal_type VARCHAR(16) NOT NULL, status VARCHAR(16) NOT NULL, created_at BIGINT NOT NULL, "
                        + "started_at BIGINT NOT NULL DEFAULT 0, ended_at BIGINT NOT NULL DEFAULT 0, "
                        + "timed_end_at BIGINT NOT NULL DEFAULT 0)",
                "CREATE TABLE IF NOT EXISTS " + ruleTable + " (goal_id VARCHAR(32) NOT NULL, target_key VARCHAR(80) NOT NULL, "
                        + "points BIGINT NOT NULL, PRIMARY KEY (goal_id, target_key))",
                "CREATE TABLE IF NOT EXISTS " + scoreTable + " (goal_id VARCHAR(32) NOT NULL, uuid VARCHAR(36) NOT NULL, "
                        + "name VARCHAR(16) NOT NULL, points BIGINT NOT NULL DEFAULT 0, PRIMARY KEY (goal_id, uuid))",
                "CREATE TABLE IF NOT EXISTS " + balanceTable + " (goal_id VARCHAR(32) NOT NULL, uuid VARCHAR(36) NOT NULL, "
                        + "target_key VARCHAR(80) NOT NULL, balance BIGINT NOT NULL DEFAULT 0, PRIMARY KEY (goal_id, uuid, target_key))");
        load();
        plugin.registerListener(this);
        flushTask = TaskManager.runTaskTimer(this::flush, FLUSH_TICKS, FLUSH_TICKS);
        expiryTask = TaskManager.runTaskTimer(this::finishExpired, 20L, FLUSH_TICKS);
        new CommunityCommand();
        plugin.getStaff().addWipePart(Material.NETHER_STAR, "ᴄᴏᴍᴍᴜɴɪᴛʏ ɢᴏᴀʟ ѕᴄᴏʀᴇѕ", player -> wipe(player.getUniqueId()));
    }

    @Override
    public void disable() {
        if (flushTask != null) {
            flushTask.cancel();
            flushTask = null;
        }
        if (expiryTask != null) {
            expiryTask.cancel();
            expiryTask = null;
        }
        flush();
    }

    /** Re-reads every goal, for when rows were written behind the module's back (a data import). */
    @Override
    public void reloadStoredData() {
        load();
    }

    private void load() {
        Database db = plugin.getDatabase();
        Map<String, CommunityGoal> fresh = new ConcurrentHashMap<>();
        db.query("SELECT goal_id, goal_type, status, created_at, started_at, ended_at, timed_end_at FROM " + goalTable, row -> {
            CommunityGoalType type = CommunityGoalType.parse(row.getString(2));
            CommunityGoalStatus status = parseStatus(row.getString(3));
            if (type != null && status != null) {
                fresh.put(row.getString(1), new CommunityGoal(row.getString(1), type, status, row.getLong(4),
                        row.getLong(5), row.getLong(6), row.getLong(7)));
            }
            return null;
        });
        db.query("SELECT goal_id, target_key, points FROM " + ruleTable, row -> {
            CommunityGoal goal = fresh.get(row.getString(1));
            if (goal != null) {
                goal.loadRule(row.getString(2), row.getLong(3));
            }
            return null;
        });
        db.query("SELECT goal_id, uuid, name, points FROM " + scoreTable, row -> {
            CommunityGoal goal = fresh.get(row.getString(1));
            if (goal != null) {
                goal.loadScore(UUID.fromString(row.getString(2)), row.getString(3), row.getLong(4));
            }
            return null;
        });
        db.query("SELECT goal_id, uuid, target_key, balance FROM " + balanceTable, row -> {
            CommunityGoal goal = fresh.get(row.getString(1));
            if (goal != null) {
                goal.loadBalance(UUID.fromString(row.getString(2)), row.getString(3), row.getLong(4));
            }
            return null;
        });
        goals.clear();
        goals.putAll(fresh);
    }

    private static CommunityGoalStatus parseStatus(String raw) {
        try {
            return raw == null ? null : CommunityGoalStatus.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    // ---- persistence ------------------------------------------------------------------------

    /** Queues writes for every changed score and mining balance. */
    private void flush() {
        Database db = plugin.getDatabase();
        for (CommunityGoal goal : goals.values()) {
            List<CommunityGoal.Score> scores = goal.drainScores();
            Map<CommunityGoal.BalanceKey, Long> balances = goal.drainBalances();
            if (scores.isEmpty() && balances.isEmpty()) {
                continue;
            }
            db.run(() -> {
                try {
                    String scoreSql = db.upsert(scoreTable, new String[]{"goal_id", "uuid"}, new String[]{"name", "points"});
                    for (CommunityGoal.Score score : scores) {
                        db.update(scoreSql, goal.getId(), score.uuid(), score.name(), score.points());
                    }
                    String balanceSql = db.upsert(balanceTable, new String[]{"goal_id", "uuid", "target_key"}, new String[]{"balance"});
                    for (Map.Entry<CommunityGoal.BalanceKey, Long> entry : balances.entrySet()) {
                        db.update(balanceSql, goal.getId(), entry.getKey().uuid(), entry.getKey().target(), entry.getValue());
                    }
                } catch (RuntimeException exception) {
                    goal.requeue(scores, balances);
                    throw exception;
                }
            });
        }
    }

    private void saveGoal(CommunityGoal goal) {
        Database db = plugin.getDatabase();
        String id = goal.getId();
        String type = goal.getType().name();
        String status = goal.getStatus().name();
        long created = goal.getCreatedAt();
        long started = goal.getStartedAt();
        long ended = goal.getEndedAt();
        long timedEnd = goal.getTimedEndAt();
        Map<String, Long> rules = goal.rules();
        db.run(() -> {
            db.update(db.upsert(goalTable, new String[]{"goal_id"},
                    new String[]{"goal_type", "status", "created_at", "started_at", "ended_at", "timed_end_at"}),
                    id, type, status, created, started, ended, timedEnd);
            String ruleSql = db.upsert(ruleTable, new String[]{"goal_id", "target_key"}, new String[]{"points"});
            for (Map.Entry<String, Long> rule : rules.entrySet()) {
                db.update(ruleSql, id, rule.getKey(), rule.getValue());
            }
        });
    }

    // ---- lookups ------------------------------------------------------------------------------

    public CommunityGoal get(String rawId) {
        String id = normalizeId(rawId);
        return id == null ? null : goals.get(id);
    }

    /** Every goal, newest first. */
    public List<CommunityGoal> all() {
        List<CommunityGoal> out = new ArrayList<>(goals.values());
        out.sort(Comparator.comparingLong(CommunityGoal::getCreatedAt).reversed());
        return out;
    }

    public List<CommunityGoal> running() {
        return all().stream().filter(CommunityGoal::isRunning).toList();
    }

    public List<String> ids() {
        return all().stream().map(CommunityGoal::getId).toList();
    }

    // ---- staff actions (each tells the sender how it went) ----------------------------------

    public void create(CommandSender sender, String rawId, String rawType) {
        String id = normalizeId(rawId);
        CommunityGoalType type = CommunityGoalType.parse(rawType);
        if (id == null) {
            send(sender, "community.bad-id");
            return;
        }
        if (type == null) {
            send(sender, "community.bad-type");
            return;
        }
        CommunityGoal goal = new CommunityGoal(id, type, CommunityGoalStatus.DRAFT, System.currentTimeMillis(), 0L, 0L, 0L);
        if (goals.putIfAbsent(id, goal) != null) {
            send(sender, "community.exists");
            return;
        }
        saveGoal(goal);
        send(sender, "community.created", "id", id, "type", type.name());
    }

    /** Sets a point rule on a draft; {@code rawActivity} may be null for a single-kind goal. */
    public void setPoints(CommandSender sender, String rawId, String rawActivity, String rawTarget, long points) {
        CommunityGoal goal = find(sender, rawId);
        if (goal == null) {
            return;
        }
        if (goal.getStatus() != CommunityGoalStatus.DRAFT) {
            send(sender, "community.not-draft");
            return;
        }
        CommunityGoalType activity;
        if (rawActivity == null) {
            if (goal.getType() == CommunityGoalType.BOTH) {
                send(sender, "community.needs-activity");
                return;
            }
            activity = goal.getType();
        } else {
            activity = CommunityGoalType.parseActivity(rawActivity);
        }
        if (activity == null || !goal.getType().supports(activity)) {
            send(sender, "community.bad-activity", "type", goal.getType().name());
            return;
        }
        if (points <= 0L) {
            send(sender, "community.bad-points");
            return;
        }
        String target = normalizeTarget(rawTarget);
        if (!validTarget(activity, target) || !goal.setRule(activity, target, points)) {
            send(sender, "community.bad-target", "kind", activity.getTargetKey());
            return;
        }
        saveGoal(goal);
        send(sender, "community.points-set", "points", points, "target", describe(activity, target), "id", goal.getId());
    }

    public void start(CommandSender sender, String rawId, long durationMillis) {
        CommunityGoal goal = find(sender, rawId);
        if (goal == null) {
            return;
        }
        if (goal.getStatus() != CommunityGoalStatus.DRAFT) {
            send(sender, "community.not-draft-start");
            return;
        }
        long now = System.currentTimeMillis();
        long endAt = 0L;
        if (durationMillis > 0L) {
            try {
                endAt = Math.addExact(now, durationMillis);
            } catch (ArithmeticException exception) {
                send(sender, "community.bad-duration");
                return;
            }
        }
        if (!goal.start(now, endAt)) {
            send(sender, "community.no-rules", "targets", goal.getType().getTargetLabel());
            return;
        }
        saveGoal(goal);
        if (endAt > 0L) {
            send(sender, "community.started-timed", "id", goal.getId(), "end", formatDate(endAt));
        } else {
            send(sender, "community.started", "id", goal.getId());
        }
    }

    public void finish(CommandSender sender, String rawId) {
        CommunityGoal goal = find(sender, rawId);
        if (goal == null) {
            return;
        }
        if (!goal.finish(System.currentTimeMillis())) {
            send(sender, "community.not-running");
            return;
        }
        finished(goal);
        send(sender, "community.finished", "id", goal.getId());
    }

    public void cancel(CommandSender sender, String rawId) {
        CommunityGoal goal = find(sender, rawId);
        if (goal == null) {
            return;
        }
        if (!goal.cancel(System.currentTimeMillis())) {
            send(sender, "community.not-cancellable");
            return;
        }
        saveGoal(goal);
        flush();
        plugin.getMessages().broadcast("community.cancelled-broadcast", "id", goal.getId());
        send(sender, "community.cancelled", "id", goal.getId());
    }

    /** Broadcasts staff text line by line; {@code \n} starts a new line. */
    public void announce(CommandSender sender, String rawId, String message) {
        CommunityGoal goal = find(sender, rawId);
        if (goal == null) {
            return;
        }
        if (message == null || message.isBlank()) {
            send(sender, "community.empty-announcement");
            return;
        }
        for (String line : message.replace("\\n", "\n").split("\\R", -1)) {
            Text.broadcast(Text.component(line));
        }
        send(sender, "community.announced", "id", goal.getId());
    }

    private void finished(CommunityGoal goal) {
        saveGoal(goal);
        flush();
        plugin.getMessages().broadcast("community.finished-broadcast", "id", goal.getId());
    }

    private void finishExpired() {
        long now = System.currentTimeMillis();
        for (CommunityGoal goal : goals.values()) {
            long end = goal.getTimedEndAt();
            if (end > 0L && now >= end && goal.finish(now)) {
                finished(goal);
            }
        }
    }

    /** Removes a player's scores from every goal (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        goals.values().forEach(goal -> goal.forget(uuid));
        plugin.getDatabase().run(() -> {
            plugin.getDatabase().update("DELETE FROM " + scoreTable + " WHERE uuid = ?", uuid);
            plugin.getDatabase().update("DELETE FROM " + balanceTable + " WHERE uuid = ?", uuid);
        });
    }

    private CommunityGoal find(CommandSender sender, String rawId) {
        CommunityGoal goal = get(rawId);
        if (goal == null) {
            send(sender, "community.unknown");
        }
        return goal;
    }

    private void send(CommandSender sender, String path, Object... placeholders) {
        plugin.getMessages().send(sender, path, placeholders);
    }

    // ---- scoring ------------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (!countable(player)) {
            return;
        }
        String target = normalizeTarget(event.getBlock().getType().name());
        for (CommunityGoal goal : goals.values()) {
            long points = goal.pointValue(CommunityGoalType.MINING, target);
            if (points > 0L) {
                goal.recordBreak(player.getUniqueId(), player.getName(), target, points);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (!countable(player)) {
            return;
        }
        String target = normalizeTarget(event.getBlockPlaced().getType().name());
        for (CommunityGoal goal : goals.values()) {
            long points = goal.pointValue(CommunityGoalType.MINING, target);
            if (points > 0L) {
                goal.recordPlace(player.getUniqueId(), player.getName(), target, points);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null || !countable(killer)) {
            return;
        }
        String target = normalizeTarget(event.getEntity().getType().name());
        for (CommunityGoal goal : goals.values()) {
            long points = goal.pointValue(CommunityGoalType.KILLING, target);
            if (points > 0L) {
                goal.addPoints(killer.getUniqueId(), killer.getName(), points);
            }
        }
    }

    private boolean countable(Player player) {
        return plugin.getConf().feature("community-goals")
                && player.getGameMode() != GameMode.CREATIVE && player.getGameMode() != GameMode.SPECTATOR
                && !Integrations.inDuels(player);
    }

    // ---- text helpers --------------------------------------------------------------------------

    public static String normalizeId(String rawId) {
        if (rawId == null) {
            return null;
        }
        String id = rawId.trim().toLowerCase(Locale.ROOT);
        return id.matches(ID_PATTERN) ? id : null;
    }

    static String normalizeTarget(String raw) {
        if (raw == null) {
            return "";
        }
        String out = raw.trim().toLowerCase(Locale.ROOT);
        return out.startsWith("minecraft:") ? out.substring("minecraft:".length()) : out;
    }

    static boolean validTarget(CommunityGoalType activity, String target) {
        if (target.equals(activity.getTargetKey())) {
            return true;
        }
        if (activity == CommunityGoalType.MINING) {
            Material material = Material.matchMaterial(target);
            return material != null && material.isBlock() && !material.isAir();
        }
        try {
            return EntityType.valueOf(target.toUpperCase(Locale.ROOT)).isAlive();
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    /** {@code All blocks} for the catch-all, else the target in title case. */
    static String describe(CommunityGoalType activity, String target) {
        if (target.equals(activity.getTargetKey())) {
            return "All " + activity.getTargetLabel();
        }
        StringBuilder out = new StringBuilder();
        for (String part : target.split("_")) {
            if (part.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return out.toString();
    }

    public static String formatDate(long millis) {
        return millis <= 0L ? "-" : DATE_FORMAT.format(Instant.ofEpochMilli(millis));
    }
}
