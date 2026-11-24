package gg.drak.opendonut.collections;

import gg.drak.opendonut.integration.Integrations;
import org.bukkit.Material;
import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.OpenDonutEssentials;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.core.PlayerLifecycle;
import gg.drak.opendonut.database.Database;
import gg.drak.opendonut.server.ServerSetting;
import gg.drak.opendonut.stats.VanillaStats;
import gg.drak.opendonut.statsync.StatsSync;
import gg.drak.opendonut.statsync.StatsSyncCommand;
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
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Hypixel-style collections: how much of each item a player has gathered, with ten levels
 * per collection. Claiming a completed level in the menu pays karma
 * ({@code collections.tier-rewards}).
 *
 * <p>Online players' amounts live in memory. Changed amounts are written every
 * {@code collections.save-interval-seconds} and on quit, so breaking blocks never costs a
 * database write each. Leaderboards write pending amounts first, then read the table.
 *
 * <p>The miscellaneous collections follow a vanilla statistic: what it gained since the
 * player joined (or since the last save) is added. With {@code collections-sync-stats} on,
 * every collection is also raised to what the player's vanilla statistics hold, on join and
 * at each save, using 2.x's mapping: blocks mined, drops and catches picked up, buckets
 * used. A sync never lowers an amount, so anything counted here beyond vanilla is kept.
 */
public final class CollectionsModule implements Module, PlayerLifecycle.PlayerData, Listener {
    private static final long BOARD_CACHE_MILLIS = 60_000L;
    public static final String ADMIN = "donutsmpcore.collections.admin";
    public static final int BOARD_SIZE = 100;

    private final OpenDonutEssentials plugin = OpenDonutEssentials.get();
    private final Map<UUID, Progress> online = new ConcurrentHashMap<>();
    private final Map<String, CachedBoard> boards = new ConcurrentHashMap<>();
    private final PlacedBlocks placed = new PlacedBlocks();
    private String amounts;
    private String claims;
    private MyScheduledTask saveTask;
    private MyScheduledTask remindTask;

    @Override
    public void enable() {
        Database db = plugin.getDatabase();
        amounts = db.table("collections");
        claims = db.table("collection_claims");
        db.schema(
                "CREATE TABLE IF NOT EXISTS " + amounts + " (uuid VARCHAR(36) NOT NULL, collection_id VARCHAR(64) NOT NULL, "
                        + "name VARCHAR(16), amount BIGINT NOT NULL DEFAULT 0, PRIMARY KEY (uuid, collection_id))",
                "CREATE TABLE IF NOT EXISTS " + claims + " (uuid VARCHAR(36) NOT NULL, collection_id VARCHAR(64) NOT NULL, "
                        + "tier INT NOT NULL, claimed_at BIGINT NOT NULL, karma BIGINT NOT NULL DEFAULT 0, "
                        + "PRIMARY KEY (uuid, collection_id, tier))");
        db.tryStatement("CREATE INDEX " + amounts + "_board ON " + amounts + " (collection_id, amount)");
        plugin.getLifecycle().register(this);
        plugin.registerListener(this);
        plugin.registerListener(placed);
        startTasks();
        new CollectionsCommand();
        new CollectionsLeaderboardCommand();
        new StatsSyncCommand("collectionsadmin", "collections", ADMIN, "collections", "Collections",
                this::sync, this::syncAll);
        plugin.getServerSettings().offer(ServerSetting.COLLECTIONS_SYNC_STATS);
        StatsSync.once("v3:collections-stats-sync", this::syncing, this::syncAll);
        plugin.getStaff().addWipePart(Material.BOOKSHELF, "ᴄᴏʟʟᴇᴄᴛɪᴏɴѕ", player -> wipe(player.getUniqueId()));
    }

    @Override
    public void disable() {
        stopTasks();
    }

    @Override
    public void reload() {
        stopTasks();
        startTasks();
    }

    private void startTasks() {
        long save = Math.max(10, plugin.getConf().integer("collections.save-interval-seconds", 60)) * 20L;
        saveTask = TaskManager.runTaskTimer(() -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                refresh(player);
            }
            saveAll();
        }, save, save);
        int minutes = plugin.getConf().integer("collections.tier-rewards.remind-interval-minutes", 60);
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

    // ---- player data ---------------------------------------------------------------------

    @Override
    public void load(UUID uuid, String name) {
        online.put(uuid, read(uuid, name));
    }

    @Override
    public void joined(Player player) {
        Progress progress = online.get(player.getUniqueId());
        if (progress != null) {
            VanillaStats stats = VanillaStats.of(player);
            CollectionCatalog.getStats().forEach((id, feed) -> progress.getBaselines().put(id, feed.amount(stats)));
            if (syncing()) {
                raise(progress, fromVanilla(stats));
            }
        }
        if (plugin.getConf().bool("collections.tier-rewards.remind-on-join", true)) {
            TaskManager.runTaskLater(player, () -> {
                if (player.isOnline()) {
                    remind(player);
                }
            }, 40L);
        }
    }

    @Override
    public void unload(Player player) {
        refresh(player);
        Progress progress = online.remove(player.getUniqueId());
        if (progress != null) {
            save(progress);
        }
    }

    /** Reads a player's amounts and claims. Blocking; call on the database thread. */
    private Progress read(UUID uuid, String name) {
        Progress progress = new Progress(uuid, name);
        Database db = plugin.getDatabase();
        db.query("SELECT collection_id, amount FROM " + amounts + " WHERE uuid = ?",
                row -> progress.getAmounts().put(row.getString(1), row.getLong(2)), uuid);
        db.query("SELECT collection_id, tier FROM " + claims + " WHERE uuid = ?",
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

    /** Queues writes for every amount that changed since the last save. */
    private void save(Progress progress) {
        List<String> changed = new ArrayList<>(progress.getDirty());
        if (changed.isEmpty()) {
            return;
        }
        progress.getDirty().removeAll(changed);
        Database db = plugin.getDatabase();
        String sql = db.upsert(amounts, new String[]{"uuid", "collection_id"}, new String[]{"name", "amount"});
        List<Object[]> rows = new ArrayList<>(changed.size());
        for (String id : changed) {
            rows.add(new Object[]{progress.getUuid(), id, progress.getName(), progress.amount(id)});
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

    /** Removes a player's collections and claims (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        Progress progress = online.get(uuid);
        if (progress != null) {
            progress.getAmounts().clear();
            progress.getDirty().clear();
            progress.getClaimed().clear();
        }
        boards.clear();
        plugin.getDatabase().run(() -> {
            plugin.getDatabase().update("DELETE FROM " + amounts + " WHERE uuid = ?", uuid);
            plugin.getDatabase().update("DELETE FROM " + claims + " WHERE uuid = ?", uuid);
        });
    }

    // ---- tracking ------------------------------------------------------------------------

    private boolean tracking(Player player, String toggle) {
        return player != null && player.getGameMode() != GameMode.CREATIVE && player.getGameMode() != GameMode.SPECTATOR
                && plugin.getConf().feature("collections") && plugin.getConf().bool("collections." + toggle, true)
                && !Integrations.inDuels(player);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        // The mark goes with the block whether or not this break counts.
        boolean playerPlaced = placed.clear(block);
        if (!tracking(event.getPlayer(), "track-block-break")) {
            return;
        }
        String id = CollectionCatalog.getBlocks().get(block.getType());
        if (id == null) {
            return;
        }
        if (CollectionCatalog.needsMaturity(block.getType())) {
            // Crops are always planted by someone, so they count once fully grown instead.
            if (block.getBlockData() instanceof Ageable crop && crop.getAge() < crop.getMaximumAge()) {
                return;
            }
        } else if (playerPlaced && !plugin.getConf().bool("collections.count-placed-blocks", false)) {
            return;
        }
        add(event.getPlayer(), id, 1L);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onKill(EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (!tracking(killer, "track-mob-kills")) {
            return;
        }
        for (ItemStack drop : event.getDrops()) {
            String id = drop == null ? null : CollectionCatalog.getDrops().get(drop.getType());
            if (id != null) {
                add(killer, id, drop.getAmount());
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() != PlayerFishEvent.State.CAUGHT_FISH || !tracking(event.getPlayer(), "track-fishing")
                || !(event.getCaught() instanceof Item caught)) {
            return;
        }
        ItemStack stack = caught.getItemStack();
        String id = CollectionCatalog.getFish().get(stack.getType());
        if (id != null) {
            add(event.getPlayer(), id, stack.getAmount());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBucket(PlayerBucketFillEvent event) {
        ItemStack filled = event.getItemStack();
        if (filled == null || !tracking(event.getPlayer(), "track-block-break")) {
            return;
        }
        String id = CollectionCatalog.getBuckets().get(filled.getType());
        if (id != null) {
            add(event.getPlayer(), id, 1L);
        }
    }

    /** Adds to a player's collection and announces every level the amount just completed. */
    public void add(Player player, String id, long delta) {
        CollectionDefinition definition = CollectionCatalog.get(id);
        Progress progress = online.get(player.getUniqueId());
        if (definition == null || progress == null || delta <= 0) {
            return;
        }
        long before = progress.amount(id);
        long after = progress.getAmounts().merge(id, delta, Long::sum);
        progress.getDirty().add(id);
        if (!rewardsEnabled()) {
            return;
        }
        for (int level = definition.tier(before) + 1; level <= definition.tier(after); level++) {
            plugin.getMessages().send(player, "collections.level-complete", "level", level,
                    "collection", definition.displayName(), "id", id, "karma", karmaFor(level));
        }
    }

    // ---- vanilla statistics --------------------------------------------------------------

    /** Whether collections follow players' vanilla statistics ({@code collections-sync-stats}). */
    public boolean syncing() {
        return plugin.getServerSettings().enabled(ServerSetting.COLLECTIONS_SYNC_STATS);
    }

    /**
     * Every collection's amount by a player's vanilla statistics: blocks mined, drops and
     * catches picked up, buckets used, and each miscellaneous collection's statistic.
     */
    public static Map<String, Long> fromVanilla(VanillaStats stats) {
        Map<String, Long> totals = new HashMap<>();
        accumulate(totals, CollectionCatalog.getBlocks(), stats, VanillaStats.Typed.MINED);
        accumulate(totals, CollectionCatalog.getDrops(), stats, VanillaStats.Typed.PICKED_UP);
        accumulate(totals, CollectionCatalog.getFish(), stats, VanillaStats.Typed.PICKED_UP);
        // Vanilla does not count bucket fills by liquid; using a lava or water bucket is the closest figure.
        accumulate(totals, CollectionCatalog.getBuckets(), stats, VanillaStats.Typed.USED);
        CollectionCatalog.getStats().forEach((id, feed) -> totals.put(id, feed.amount(stats)));
        return totals;
    }

    private static void accumulate(Map<String, Long> totals, Map<Material, String> source, VanillaStats stats,
                                   VanillaStats.Typed typed) {
        source.forEach((material, id) -> totals.merge(id, stats.get(typed, material), Long::sum));
    }

    /** Raises amounts to {@code totals} where those are higher. Levels are not announced; reminders cover them. */
    private static void raise(Progress progress, Map<String, Long> totals) {
        totals.forEach((id, amount) -> {
            if (amount > progress.amount(id)) {
                progress.getAmounts().put(id, amount);
                progress.getDirty().add(id);
            }
        });
    }

    /**
     * Adds what the miscellaneous collections' statistics gained since the last look, then
     * raises everything to the statistics when syncing. Main thread.
     */
    private void refresh(Player player) {
        Progress progress = online.get(player.getUniqueId());
        if (progress == null) {
            return;
        }
        VanillaStats stats = VanillaStats.of(player);
        boolean counting = plugin.getConf().feature("collections");
        CollectionCatalog.getStats().forEach((id, feed) -> {
            long now = feed.amount(stats);
            Long before = progress.getBaselines().put(id, now);
            if (counting && before != null && now > before) {
                add(player, id, now - before);
            }
        });
        if (syncing()) {
            raise(progress, fromVanilla(stats));
        }
    }

    /**
     * Raises one player's collections to their vanilla statistics: live when online, else
     * from their stats file.
     */
    public CompletableFuture<StatsSync.Result> sync(OfflinePlayer target) {
        Player player = target.getPlayer();
        Progress live = player == null ? null : online.get(player.getUniqueId());
        if (live != null) {
            syncLive(player, live);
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

    /** Raises every online player's collections live, then everyone else's from their stats file. Main thread. */
    public CompletableFuture<StatsSync.Result> syncAll() {
        int live = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            Progress progress = online.get(player.getUniqueId());
            if (progress != null) {
                syncLive(player, progress);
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

    private void syncLive(Player player, Progress progress) {
        VanillaStats stats = VanillaStats.of(player);
        CollectionCatalog.getStats().forEach((id, feed) -> progress.getBaselines().put(id, feed.amount(stats)));
        raise(progress, fromVanilla(stats));
        save(progress);
    }

    /** Raises an offline player's saved amounts to their stats file. Database thread; false without a file. */
    private boolean syncSaved(UUID uuid, String name) {
        Optional<VanillaStats> stats = VanillaStats.read(uuid);
        if (stats.isEmpty()) {
            return false;
        }
        Database db = plugin.getDatabase();
        String known = name != null ? name
                : db.queryOne("SELECT MAX(name) FROM " + amounts + " WHERE uuid = ?", row -> row.getString(1), uuid).orElse(null);
        Progress progress = read(uuid, known);
        raise(progress, fromVanilla(stats.get()));
        String sql = db.upsert(amounts, new String[]{"uuid", "collection_id"}, new String[]{"name", "amount"});
        for (String id : progress.getDirty()) {
            db.update(sql, uuid, id, known, progress.amount(id));
        }
        return true;
    }

    // ---- rewards -------------------------------------------------------------------------

    public boolean rewardsEnabled() {
        return plugin.getConf().bool("collections.tier-rewards.enabled", true);
    }

    /** Karma for claiming {@code level} (1-based); levels past the configured list pay the last entry. */
    public long karmaFor(int level) {
        List<Long> list = plugin.getConf().yaml().getLongList("collections.tier-rewards.karma-per-level");
        long[] defaults = {10L, 25L, 50L, 100L, 175L, 275L, 400L, 600L, 900L, 1500L};
        if (level < 1) {
            return 0L;
        }
        if (!list.isEmpty()) {
            return Math.max(0L, list.get(Math.min(level, list.size()) - 1));
        }
        return defaults[Math.min(level, defaults.length) - 1];
    }

    public int unclaimed(Progress progress, CollectionDefinition definition) {
        if (!rewardsEnabled()) {
            return 0;
        }
        int count = 0;
        for (int level = 1; level <= definition.tier(progress.amount(definition.id())); level++) {
            if (!progress.isClaimed(definition.id(), level)) {
                count++;
            }
        }
        return count;
    }

    public int unclaimed(Progress progress) {
        int count = 0;
        for (CollectionDefinition definition : CollectionCatalog.getDefinitions().values()) {
            count += unclaimed(progress, definition);
        }
        return count;
    }

    private void remind(Player player) {
        Progress progress = online.get(player.getUniqueId());
        if (progress == null || !plugin.getConf().feature("collections") || !rewardsEnabled()) {
            return;
        }
        int waiting = unclaimed(progress);
        if (waiting <= 0) {
            return;
        }
        String first = "";
        for (CollectionDefinition definition : CollectionCatalog.getDefinitions().values()) {
            if (unclaimed(progress, definition) > 0) {
                first = definition.id();
                break;
            }
        }
        plugin.getMessages().send(player, "collections.remind", "count", waiting, "id", first);
    }

    public enum ClaimResult {
        CLAIMED, DISABLED, LOCKED, ALREADY_CLAIMED, KARMA_OFF
    }

    /** Claims a completed level for an online player and pays its karma. Main thread. */
    public ClaimResult claim(Player player, CollectionDefinition definition, int level) {
        Progress progress = online.get(player.getUniqueId());
        if (!rewardsEnabled()) {
            return ClaimResult.DISABLED;
        }
        if (plugin.getKarma() == null || !plugin.getConf().feature("karma")) {
            return ClaimResult.KARMA_OFF;
        }
        if (progress == null || level < 1 || level > definition.levels()
                || progress.amount(definition.id()) < definition.threshold(level)) {
            return ClaimResult.LOCKED;
        }
        // The in-memory set is the guard: a second click finds the key already present.
        if (!progress.getClaimed().add(claimKey(definition.id(), level))) {
            return ClaimResult.ALREADY_CLAIMED;
        }
        long karma = karmaFor(level);
        Database db = plugin.getDatabase();
        UUID uuid = player.getUniqueId();
        String sql = db.upsert(claims, new String[]{"uuid", "collection_id", "tier"}, new String[]{"claimed_at", "karma"});
        long now = System.currentTimeMillis();
        db.run(() -> db.update(sql, uuid, definition.id(), level, now, karma));
        plugin.getKarma().add(uuid, karma);
        plugin.getMessages().send(player, "collections.claimed", "level", level,
                "collection", definition.displayName(), "karma", karma);
        return ClaimResult.CLAIMED;
    }

    // ---- leaderboards --------------------------------------------------------------------

    /** Top players for one collection. Completes on the database thread. */
    public CompletableFuture<List<Ranked>> top(CollectionDefinition definition) {
        return board("id:" + definition.id(), List.of(definition.id()));
    }

    /** Top players by the sum of a category's collections. */
    public CompletableFuture<List<Ranked>> top(CollectionCategory category) {
        return board("category:" + category.id(), CollectionCatalog.in(category).stream().map(CollectionDefinition::id).toList());
    }

    /** Top players by every item they have collected, across the summable categories. */
    public CompletableFuture<List<Ranked>> topOverall() {
        return board("overall", CollectionCatalog.getDefinitions().values().stream()
                .filter(definition -> definition.category().summable()).map(CollectionDefinition::id).toList());
    }

    private CompletableFuture<List<Ranked>> board(String key, Collection<String> ids) {
        CachedBoard cached = boards.get(key);
        if (cached != null && System.currentTimeMillis() - cached.getAt() < BOARD_CACHE_MILLIS) {
            return CompletableFuture.completedFuture(cached.getRows());
        }
        // Writes queue ahead of the read on the same thread, so the board includes them.
        saveAll();
        String in = String.join(", ", ids.stream().map(id -> "?").toList());
        String sql = "SELECT uuid, MAX(name), SUM(amount) AS total FROM " + amounts + " WHERE collection_id IN (" + in + ") "
                + "GROUP BY uuid ORDER BY total DESC LIMIT " + BOARD_SIZE;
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

    public record Ranked(UUID uuid, String name, long amount) {
    }

    @Getter
    @RequiredArgsConstructor
    private static final class CachedBoard {
        private final long at;
        private final List<Ranked> rows;
    }

    /** One player's amounts and claimed levels. */
    @Getter
    @RequiredArgsConstructor
    public static final class Progress {
        private final UUID uuid;
        private final String name;
        private final Map<String, Long> amounts = new ConcurrentHashMap<>();
        private final Set<String> claimed = ConcurrentHashMap.newKeySet();
        private final Set<String> dirty = ConcurrentHashMap.newKeySet();
        /** Each miscellaneous collection's statistic when last counted, while online. */
        private final Map<String, Long> baselines = new ConcurrentHashMap<>();

        public long amount(String id) {
            return amounts.getOrDefault(id, 0L);
        }

        public boolean isClaimed(String id, int level) {
            return claimed.contains(claimKey(id, level));
        }

        public long total(Collection<CollectionDefinition> definitions) {
            long total = 0;
            for (CollectionDefinition definition : definitions) {
                total += amount(definition.id());
            }
            return total;
        }
    }
}
