package gg.drak.opencore.slayer;

import gg.drak.opencore.util.Keys;
import gg.drak.opencore.OpenCoreEssentials;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.core.PlayerLifecycle;
import gg.drak.opencore.database.Database;
import gg.drak.opencore.integration.Integrations;
import gg.drak.opencore.server.ServerSetting;
import gg.drak.opencore.stats.VanillaStats;
import gg.drak.opencore.statsync.StatsSync;
import gg.drak.opencore.util.Compat;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongUnaryOperator;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.SpawnerSpawnEvent;
import org.bukkit.persistence.PersistentDataType;

/**
 * Slayer: how many of each mob a player has killed, with ten levels per mob. Claiming a
 * completed level in the menu pays karma ({@code slayer.tier-rewards}).
 *
 * <p>Online players' kills live in memory. Changed counts are written every
 * {@code slayer.save-interval-seconds} and on quit. Leaderboards write pending counts first,
 * then read the table.
 *
 * <p>With {@code slayer-sync-stats} on, every count is also raised to the player's vanilla
 * {@code minecraft:killed} statistic, on join and at each save. A sync never lowers a count.
 */
public final class SlayerModule implements Module, PlayerLifecycle.PlayerData, Listener {
    private static final long BOARD_CACHE_MILLIS = 60_000L;
    public static final String ADMIN = "opencore.commands.slayeradmin.default";
    public static final int BOARD_SIZE = 100;

    private static final NamespacedKey SPAWNER_KEY = Keys.of("spawner");
    /** Whether the server remembers spawn reasons itself (Paper); hybrids may not, even with Paper events. */
    private static final boolean KNOWS_SPAWN_REASON = Compat.method(org.bukkit.entity.Entity.class, "getEntitySpawnReason") != null;

    private final OpenCoreEssentials plugin = OpenCoreEssentials.get();
    private final Map<UUID, Progress> online = new ConcurrentHashMap<>();
    private final Map<String, CachedBoard> boards = new ConcurrentHashMap<>();
    private String kills;
    private String claims;
    private MyScheduledTask saveTask;
    private MyScheduledTask remindTask;

    @Override
    public void enable() {
        Database db = plugin.getDatabase();
        kills = db.table("slayer");
        claims = db.table("slayer_claims");
        db.schema(
                "CREATE TABLE IF NOT EXISTS " + kills + " (uuid VARCHAR(36) NOT NULL, mob_id VARCHAR(64) NOT NULL, "
                        + "name VARCHAR(16), kills BIGINT NOT NULL DEFAULT 0, PRIMARY KEY (uuid, mob_id))",
                "CREATE TABLE IF NOT EXISTS " + claims + " (uuid VARCHAR(36) NOT NULL, mob_id VARCHAR(64) NOT NULL, "
                        + "tier INT NOT NULL, claimed_at BIGINT NOT NULL, karma BIGINT NOT NULL DEFAULT 0, "
                        + "PRIMARY KEY (uuid, mob_id, tier))");
        db.tryStatement("CREATE INDEX " + kills + "_board ON " + kills + " (mob_id, kills)");
        plugin.getLifecycle().register(this);
        plugin.registerListener(this);
        loadMythicTracks();
        startTasks();
        new SlayerCommand();
        new SlayerLeaderboardCommand();
        new SlayerAdminCommand();
        plugin.getServerSettings().offer(ServerSetting.SLAYER_SYNC_STATS);
        StatsSync.once("v3:slayer-stats-sync", this::syncing, this::syncAll);
        plugin.getStaff().addWipePart(Material.IRON_SWORD, "slayer", player -> wipe(player.getUniqueId()));
    }

    @Override
    public void disable() {
        stopTasks();
    }

    @Override
    public void reload() {
        stopTasks();
        loadMythicTracks();
        boards.clear();
        startTasks();
    }

    /**
     * Reads {@code slayer.mythic-mobs.tracks}. Tracks load whether or not MythicMobs is installed,
     * so counts already earned stay visible while it is missing.
     */
    private void loadMythicTracks() {
        int loaded = SlayerCatalog.loadMythic(plugin.getConf().yaml().getConfigurationSection("slayer.mythic-mobs.tracks"),
                plugin::logWarning);
        if (loaded > 0) {
            plugin.logInfo("Loaded " + loaded + " MythicMobs slayer track" + (loaded == 1 ? "" : "s") + ".");
        }
    }

    private void startTasks() {
        long save = Math.max(10, plugin.getConf().integer("slayer.save-interval-seconds", 60)) * 20L;
        saveTask = TaskManager.runTaskTimer(() -> {
            if (syncing()) {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    Progress progress = online.get(player.getUniqueId());
                    if (progress != null) {
                        raise(progress, fromVanilla(VanillaStats.of(player)));
                    }
                }
            }
            saveAll();
        }, save, save);
        int minutes = plugin.getConf().integer("slayer.tier-rewards.remind-interval-minutes", 60);
        if (minutes > 0) {
            long period = minutes * 60L * 20L;
            remindTask = TaskManager.runTaskTimer(() -> {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    remind(player);
                }
            }, period, period);
        }
    }

    private void stopTasks() {
        if (saveTask != null) {
            saveTask.cancel();
            saveTask = null;
        }
        if (remindTask != null) {
            remindTask.cancel();
            remindTask = null;
        }
    }

    public boolean enabled() {
        return plugin.getConf().feature("slayer");
    }

    // ---- player data ---------------------------------------------------------------------

    @Override
    public void load(UUID uuid, String name) {
        online.put(uuid, read(uuid, name));
    }

    @Override
    public void joined(Player player) {
        Progress progress = online.get(player.getUniqueId());
        if (progress != null && syncing()) {
            raise(progress, fromVanilla(VanillaStats.of(player)));
        }
        if (plugin.getConf().bool("slayer.tier-rewards.remind-on-join", true)) {
            TaskManager.runTaskLater(player, () -> {
                if (player.isOnline()) {
                    remind(player);
                }
            }, 40L);
        }
    }

    @Override
    public void unload(Player player) {
        Progress progress = online.remove(player.getUniqueId());
        if (progress != null) {
            if (syncing()) {
                raise(progress, fromVanilla(VanillaStats.of(player)));
            }
            save(progress);
        }
    }

    /** Reads a player's kills and claims. Blocking; call on the database thread. */
    private Progress read(UUID uuid, String name) {
        Progress progress = new Progress(uuid, name);
        Database db = plugin.getDatabase();
        db.query("SELECT mob_id, kills FROM " + kills + " WHERE uuid = ?",
                row -> progress.getKills().put(row.getString(1), row.getLong(2)), uuid);
        db.query("SELECT mob_id, tier FROM " + claims + " WHERE uuid = ?",
                row -> progress.getClaimed().add(claimKey(row.getString(1), row.getInt(2))), uuid);
        return progress;
    }

    /**
     * A player's progress: the live copy for online players, otherwise a fresh read.
     * Completes on the database thread.
     */
    public CompletableFuture<Progress> progress(UUID uuid, String name) {
        Progress live = online.get(uuid);
        if (live != null) {
            return CompletableFuture.completedFuture(live);
        }
        return plugin.getDatabase().supply(() -> read(uuid, name));
    }

    private String upsertSql() {
        return plugin.getDatabase().upsert(kills, new String[]{"uuid", "mob_id"}, new String[]{"name", "kills"});
    }

    /** Queues writes for every count that changed since the last save. */
    private void save(Progress progress) {
        List<String> changed = new ArrayList<>(progress.getDirty());
        if (changed.isEmpty()) {
            return;
        }
        progress.getDirty().removeAll(changed);
        Database db = plugin.getDatabase();
        String sql = upsertSql();
        List<Object[]> rows = new ArrayList<>(changed.size());
        for (String id : changed) {
            rows.add(new Object[]{progress.getUuid(), id, progress.getName(), progress.kills(id)});
        }
        db.run(() -> {
            for (Object[] row : rows) {
                db.update(sql, row);
            }
        });
    }

    private void saveAll() {
        online.values().forEach(this::save);
    }

    /** Removes a player's kills and claims (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        reset(uuid, null);
    }

    // ---- tracking ------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        Player killer = entity.getKiller();
        if (killer == null || killer.getGameMode() == GameMode.CREATIVE || killer.getGameMode() == GameMode.SPECTATOR
                || !enabled()) {
            return;
        }
        // A MythicMobs mob counts toward the track set up for its type, never toward the
        // vanilla track of the entity it is built on (unless count-as-vanilla is on).
        String mythicType = Integrations.mythicMobType(entity);
        SlayerDefinition definition = mythicType == null ? null : SlayerCatalog.getMythic(mythicType);
        if (definition == null && (mythicType == null
                || plugin.getConf().bool("slayer.mythic-mobs.count-as-vanilla", false))) {
            definition = SlayerCatalog.get(entity.getType());
        }
        if (definition == null) {
            return;
        }
        if (!plugin.getConf().bool("slayer.count-spawner-mobs", true)
                && fromSpawner(entity)) {
            return;
        }
        add(killer, definition, 1L);
    }

    /**
     * Paper remembers every entity's spawn reason. Elsewhere spawner mobs are tagged as they
     * spawn, which only covers mobs spawned while OpenCore was running.
     */
    private boolean fromSpawner(LivingEntity entity) {
        Object reason = Compat.call(entity, "getEntitySpawnReason");
        if (reason != Compat.MISSING) {
            return reason == CreatureSpawnEvent.SpawnReason.SPAWNER;
        }
        return entity.getPersistentDataContainer().has(SPAWNER_KEY, PersistentDataType.BYTE);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onSpawnerSpawn(SpawnerSpawnEvent event) {
        if (!KNOWS_SPAWN_REASON && event.getEntity() instanceof LivingEntity living) {
            living.getPersistentDataContainer().set(SPAWNER_KEY, PersistentDataType.BYTE, (byte) 1);
        }
    }

    /** Adds kills to an online player's track and announces every level the count just completed. */
    public void add(Player player, SlayerDefinition definition, long delta) {
        Progress progress = online.get(player.getUniqueId());
        if (progress == null || delta <= 0) {
            return;
        }
        long before = progress.kills(definition.id());
        long after = progress.getKills().merge(definition.id(), delta, Long::sum);
        progress.getDirty().add(definition.id());
        if (!rewardsEnabled()) {
            return;
        }
        for (int level = definition.tier(before) + 1; level <= definition.tier(after); level++) {
            plugin.getMessages().send(player, "slayer.level-complete", "level", level,
                    "mob", definition.displayName(), "id", definition.id(), "karma", karmaFor(level));
        }
    }

    // ---- admin edits ---------------------------------------------------------------------

    /**
     * Changes a player's kills for the given mobs: live when online, else in the table.
     * Counts never go below zero. Levels reached this way are not announced; reminders cover them.
     */
    public CompletableFuture<Void> modify(UUID uuid, String name, Collection<SlayerDefinition> mobs, LongUnaryOperator change) {
        boards.clear();
        Progress live = online.get(uuid);
        if (live != null) {
            for (SlayerDefinition mob : mobs) {
                live.getKills().put(mob.id(), Math.max(0L, change.applyAsLong(live.kills(mob.id()))));
                live.getDirty().add(mob.id());
            }
            save(live);
            return CompletableFuture.completedFuture(null);
        }
        return plugin.getDatabase().supply(() -> {
            Progress progress = read(uuid, name);
            String known = name != null ? name : knownName(uuid);
            String sql = upsertSql();
            for (SlayerDefinition mob : mobs) {
                plugin.getDatabase().update(sql, uuid, mob.id(), known, Math.max(0L, change.applyAsLong(progress.kills(mob.id()))));
            }
            return null;
        });
    }

    /** Clears a player's kills and claimed levels for one mob, or for every mob when {@code mob} is null. */
    public CompletableFuture<Void> reset(UUID uuid, SlayerDefinition mob) {
        boards.clear();
        Progress live = online.get(uuid);
        if (live != null) {
            if (mob == null) {
                live.getKills().clear();
                live.getDirty().clear();
                live.getClaimed().clear();
            } else {
                live.getKills().remove(mob.id());
                live.getDirty().remove(mob.id());
                live.getClaimed().removeIf(key -> key.startsWith(mob.id() + ":"));
            }
        }
        Database db = plugin.getDatabase();
        return db.supply(() -> {
            if (mob == null) {
                db.update("DELETE FROM " + kills + " WHERE uuid = ?", uuid);
                db.update("DELETE FROM " + claims + " WHERE uuid = ?", uuid);
            } else {
                db.update("DELETE FROM " + kills + " WHERE uuid = ? AND mob_id = ?", uuid, mob.id());
                db.update("DELETE FROM " + claims + " WHERE uuid = ? AND mob_id = ?", uuid, mob.id());
            }
            return null;
        });
    }

    /** The name last stored for a player, for writes made while they are offline. Database thread. */
    private String knownName(UUID uuid) {
        return plugin.getDatabase().queryOne("SELECT MAX(name) FROM " + kills + " WHERE uuid = ?",
                row -> row.getString(1), uuid).orElse(null);
    }

    // ---- vanilla statistics --------------------------------------------------------------

    /** Whether slayer follows players' vanilla kill statistics ({@code slayer-sync-stats}). */
    public boolean syncing() {
        return plugin.getServerSettings().enabled(ServerSetting.SLAYER_SYNC_STATS);
    }

    /** Every mob's kill count by a player's vanilla {@code minecraft:killed} statistic. */
    public static Map<String, Long> fromVanilla(VanillaStats stats) {
        Map<String, Long> totals = new HashMap<>();
        SlayerCatalog.getByType().forEach((type, definition) -> totals.put(definition.id(), stats.killed(type)));
        return totals;
    }

    /** Raises counts to {@code totals} where those are higher. Levels are not announced; reminders cover them. */
    private static void raise(Progress progress, Map<String, Long> totals) {
        totals.forEach((id, amount) -> {
            if (amount > progress.kills(id)) {
                progress.getKills().put(id, amount);
                progress.getDirty().add(id);
            }
        });
    }

    /** Raises one player's kills to their vanilla statistics: live when online, else from their stats file. */
    public CompletableFuture<StatsSync.Result> sync(OfflinePlayer target) {
        Player player = target.getPlayer();
        Progress live = player == null ? null : online.get(player.getUniqueId());
        if (live != null) {
            raise(live, fromVanilla(VanillaStats.of(player)));
            save(live);
            boards.clear();
            return CompletableFuture.completedFuture(StatsSync.Result.of(1, 0, true));
        }
        UUID uuid = target.getUniqueId();
        String name = target.getName();
        boolean folder = VanillaStats.folder() != null;
        return plugin.getDatabase().supply(() -> {
            boolean synced = syncSaved(uuid, name);
            boards.clear();
            return StatsSync.Result.of(synced ? 1 : 0, synced ? 0 : 1, folder);
        });
    }

    /** Raises every online player's kills live, then everyone else's from their stats file. Main thread. */
    public CompletableFuture<StatsSync.Result> syncAll() {
        int live = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            Progress progress = online.get(player.getUniqueId());
            if (progress != null) {
                raise(progress, fromVanilla(VanillaStats.of(player)));
                save(progress);
                live++;
            }
        }
        Map<UUID, String> saved = new LinkedHashMap<>();
        for (UUID uuid : VanillaStats.savedPlayers()) {
            if (!online.containsKey(uuid)) {
                saved.put(uuid, Bukkit.getOfflinePlayer(uuid).getName());
            }
        }
        int synced = live;
        boolean folder = VanillaStats.folder() != null;
        return plugin.getDatabase().supply(() -> {
            int done = 0;
            for (Map.Entry<UUID, String> entry : saved.entrySet()) {
                if (syncSaved(entry.getKey(), entry.getValue())) {
                    done++;
                }
            }
            boards.clear();
            return StatsSync.Result.of(synced + done, saved.size() - done, folder);
        });
    }

    /** Raises an offline player's saved kills to their stats file. Database thread; false without a file. */
    private boolean syncSaved(UUID uuid, String name) {
        Optional<VanillaStats> stats = VanillaStats.read(uuid);
        if (stats.isEmpty()) {
            return false;
        }
        String known = name != null ? name : knownName(uuid);
        Progress progress = read(uuid, known);
        raise(progress, fromVanilla(stats.get()));
        String sql = upsertSql();
        for (String id : progress.getDirty()) {
            plugin.getDatabase().update(sql, uuid, id, known, progress.kills(id));
        }
        return true;
    }

    // ---- rewards -------------------------------------------------------------------------

    public boolean rewardsEnabled() {
        return plugin.getConf().bool("slayer.tier-rewards.enabled", true);
    }

    /** Karma for claiming {@code level} (1-based); levels past the configured list pay the last entry. */
    public long karmaFor(int level) {
        List<Long> list = plugin.getConf().yaml().getLongList("slayer.tier-rewards.karma-per-level");
        long[] defaults = {10L, 25L, 50L, 100L, 175L, 275L, 400L, 600L, 900L, 1500L};
        if (level < 1) {
            return 0L;
        }
        if (!list.isEmpty()) {
            return Math.max(0L, list.get(Math.min(level, list.size()) - 1));
        }
        return defaults[Math.min(level, defaults.length) - 1];
    }

    public int unclaimed(Progress progress, SlayerDefinition definition) {
        if (!rewardsEnabled()) {
            return 0;
        }
        int count = 0;
        for (int level = 1; level <= definition.tier(progress.kills(definition.id())); level++) {
            if (!progress.isClaimed(definition.id(), level)) {
                count++;
            }
        }
        return count;
    }

    public int unclaimed(Progress progress) {
        int count = 0;
        for (SlayerDefinition definition : SlayerCatalog.getDefinitions().values()) {
            count += unclaimed(progress, definition);
        }
        return count;
    }

    private void remind(Player player) {
        Progress progress = online.get(player.getUniqueId());
        if (progress == null || !enabled() || !rewardsEnabled()) {
            return;
        }
        int waiting = unclaimed(progress);
        if (waiting <= 0) {
            return;
        }
        String first = "";
        for (SlayerDefinition definition : SlayerCatalog.getDefinitions().values()) {
            if (unclaimed(progress, definition) > 0) {
                first = definition.id();
                break;
            }
        }
        plugin.getMessages().send(player, "slayer.remind", "count", waiting, "id", first);
    }

    public enum ClaimResult {
        CLAIMED, DISABLED, LOCKED, ALREADY_CLAIMED, KARMA_OFF
    }

    /** Claims a completed level for an online player and pays its karma. Main thread. */
    public ClaimResult claim(Player player, SlayerDefinition definition, int level) {
        Progress progress = online.get(player.getUniqueId());
        if (!rewardsEnabled()) {
            return ClaimResult.DISABLED;
        }
        if (plugin.getKarma() == null || !plugin.getConf().feature("karma")) {
            return ClaimResult.KARMA_OFF;
        }
        if (progress == null || level < 1 || level > definition.levels()
                || progress.kills(definition.id()) < definition.threshold(level)) {
            return ClaimResult.LOCKED;
        }
        // The in-memory set is the guard: a second click finds the key already present.
        if (!progress.getClaimed().add(claimKey(definition.id(), level))) {
            return ClaimResult.ALREADY_CLAIMED;
        }
        long karma = karmaFor(level);
        UUID uuid = player.getUniqueId();
        List<Object[]> row = new ArrayList<>(1);
        row.add(new Object[]{definition.id(), level, karma});
        storeClaims(uuid, row);
        plugin.getKarma().add(uuid, karma);
        plugin.getMessages().send(player, "slayer.claimed", "level", level, "mob", definition.displayName(), "karma", karma);
        return ClaimResult.CLAIMED;
    }

    /** What {@link #collect} claimed: {@code result} is {@code CLAIMED} even when nothing was waiting. */
    public record Collected(ClaimResult result, int count, long karma) {
    }

    /**
     * Claims every completed, unclaimed level of the given mobs for an online player and pays
     * their karma in one sum. Sends no message; the caller reports the totals. Main thread.
     */
    public Collected collect(Player player, Collection<SlayerDefinition> definitions) {
        if (!rewardsEnabled()) {
            return new Collected(ClaimResult.DISABLED, 0, 0L);
        }
        if (plugin.getKarma() == null || !plugin.getConf().feature("karma")) {
            return new Collected(ClaimResult.KARMA_OFF, 0, 0L);
        }
        Progress progress = online.get(player.getUniqueId());
        if (progress == null) {
            return new Collected(ClaimResult.LOCKED, 0, 0L);
        }
        List<Object[]> rows = new ArrayList<>();
        long total = 0L;
        for (SlayerDefinition definition : definitions) {
            int reached = definition.tier(progress.kills(definition.id()));
            for (int level = 1; level <= reached; level++) {
                // The in-memory set is the guard, as in claim: a level already present is skipped.
                if (progress.getClaimed().add(claimKey(definition.id(), level))) {
                    long karma = karmaFor(level);
                    rows.add(new Object[]{definition.id(), level, karma});
                    total += karma;
                }
            }
        }
        if (!rows.isEmpty()) {
            storeClaims(player.getUniqueId(), rows);
            plugin.getKarma().add(player.getUniqueId(), total);
        }
        return new Collected(ClaimResult.CLAIMED, rows.size(), total);
    }

    /** Queues claim rows of {@code {mob id, level, karma}} for one player. */
    private void storeClaims(UUID uuid, List<Object[]> rows) {
        Database db = plugin.getDatabase();
        String sql = db.upsert(claims, new String[]{"uuid", "mob_id", "tier"}, new String[]{"claimed_at", "karma"});
        long now = System.currentTimeMillis();
        db.run(() -> {
            for (Object[] row : rows) {
                db.update(sql, uuid, row[0], row[1], now, row[2]);
            }
        });
    }

    // ---- leaderboards --------------------------------------------------------------------

    /** Top players for one mob. Completes on the database thread. */
    public CompletableFuture<List<Ranked>> top(SlayerDefinition definition) {
        return board("id:" + definition.id(), List.of(definition.id()));
    }

    /** Top players by the sum of a category's kills. */
    public CompletableFuture<List<Ranked>> top(SlayerCategory category) {
        return board("category:" + category.id(), SlayerCatalog.in(category).stream().map(SlayerDefinition::id).toList());
    }

    /** Top players by every mob they have slain. */
    public CompletableFuture<List<Ranked>> topOverall() {
        return board("overall", SlayerCatalog.getDefinitions().keySet());
    }

    private CompletableFuture<List<Ranked>> board(String key, Collection<String> ids) {
        CachedBoard cached = boards.get(key);
        if (cached != null && System.currentTimeMillis() - cached.getAt() < BOARD_CACHE_MILLIS) {
            return CompletableFuture.completedFuture(cached.getRows());
        }
        // Writes queue ahead of the read on the same thread, so the board includes them.
        saveAll();
        String in = String.join(", ", ids.stream().map(id -> "?").toList());
        String sql = "SELECT uuid, MAX(name), SUM(kills) AS total FROM " + kills + " WHERE mob_id IN (" + in + ") "
                + "GROUP BY uuid HAVING SUM(kills) > 0 ORDER BY total DESC LIMIT " + BOARD_SIZE;
        return plugin.getDatabase().supply(() -> {
            List<Ranked> rows = plugin.getDatabase().query(sql,
                    row -> new Ranked(UUID.fromString(row.getString(1)), row.getString(2), row.getLong(3)), ids.toArray());
            boards.put(key, new CachedBoard(System.currentTimeMillis(), rows));
            return rows;
        });
    }

    public static String claimKey(String id, int level) {
        return id + ":" + level;
    }

    public record Ranked(UUID uuid, String name, long kills) {
    }

    @Getter
    @RequiredArgsConstructor
    private static final class CachedBoard {
        private final long at;
        private final List<Ranked> rows;
    }

    /** One player's kill counts and claimed levels. */
    @Getter
    @RequiredArgsConstructor
    public static final class Progress {
        private final UUID uuid;
        private final String name;
        private final Map<String, Long> kills = new ConcurrentHashMap<>();
        private final Set<String> claimed = ConcurrentHashMap.newKeySet();
        private final Set<String> dirty = ConcurrentHashMap.newKeySet();

        public long kills(String id) {
            return kills.getOrDefault(id, 0L);
        }

        public boolean isClaimed(String id, int level) {
            return claimed.contains(claimKey(id, level));
        }

        public long total(Collection<SlayerDefinition> definitions) {
            long total = 0;
            for (SlayerDefinition definition : definitions) {
                total += kills(definition.id());
            }
            return total;
        }
    }
}
