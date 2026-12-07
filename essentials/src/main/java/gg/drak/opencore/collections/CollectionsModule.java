package gg.drak.opencore.collections;

import gg.drak.opencore.OpenCoreEssentials;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.core.PlayerLifecycle;
import gg.drak.opencore.currency.CurrencyCommand;
import gg.drak.opencore.database.Database;
import gg.drak.opencore.economy.BalanceStore;
import gg.drak.opencore.server.ServerSetting;
import gg.drak.opencore.stats.VanillaStats;
import gg.drak.opencore.statsync.StatsSync;
import gg.drak.opencore.statsync.StatsSyncCommand;
import gg.drak.opencore.util.Numbers;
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
import org.bukkit.Material;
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
 * per collection. Claiming a completed level pays karma, experience and collection points
 * ({@code tier-rewards} in {@code collections.yml}); points are spent in the collection shop.
 * A daily set of goals ({@link DailyCollections}) pays its own reward per completed goal.
 *
 * <p>Online players' amounts live in memory. Changed amounts are written every
 * {@code save-interval-seconds} and on quit, so breaking blocks never costs a
 * database write each. Leaderboards write pending amounts first, then read the table.
 *
 * <p>The miscellaneous collections follow a vanilla statistic: what it gained since the
 * player joined (or since the last save) is added. With {@code collections-sync-stats} on,
 * every collection is also raised to what the player's vanilla statistics hold, on join and
 * at each save, using 2.x's mapping: blocks mined, drops and catches picked up, buckets
 * used. A sync never lowers an amount, so anything counted here beyond vanilla is kept.
 * Daily goals count only what {@link #add} adds, never a sync.
 */
public final class CollectionsModule implements Module, PlayerLifecycle.PlayerData, Listener {
    private static final long BOARD_CACHE_MILLIS = 60_000L;
    /** Add, set and remove collection points with {@code /collectionpoints}. */
    public static final String ADMIN = "opencore.commands.collectionpoints.admin";
    /** Sync players' collections with {@code /collectionsadmin}. */
    public static final String SYNC = "opencore.commands.collectionsadmin.default";
    public static final int BOARD_SIZE = 100;
    /** The id {@code /collections collect} and {@code /collections open} use for the daily goals. */
    public static final String DAILY = "daily";
    /** Daily progress older than this many days is deleted on startup. */
    private static final long DAILY_KEEP_DAYS = 7L;

    private final OpenCoreEssentials plugin = OpenCoreEssentials.get();
    private final Map<UUID, Progress> online = new ConcurrentHashMap<>();
    private final Map<String, CachedBoard> boards = new ConcurrentHashMap<>();
    private final PlacedBlocks placed = new PlacedBlocks();
    @Getter
    private final DailyCollections daily = new DailyCollections();
    @Getter
    private final CollectionShop shop = new CollectionShop(this);
    /** Collection points, earned by claiming levels and daily goals. */
    @Getter
    private BalanceStore points;
    private String amounts;
    private String claims;
    private String dailyTable;
    private MyScheduledTask saveTask;
    private MyScheduledTask remindTask;
    private MyScheduledTask dayTask;
    private long currentDay = DailyCollections.today();

    @Override
    public void enable() {
        Database db = plugin.getDatabase();
        amounts = db.table("collections");
        claims = db.table("collection_claims");
        dailyTable = db.table("collection_daily");
        db.schema(
                "CREATE TABLE IF NOT EXISTS " + amounts + " (uuid VARCHAR(36) NOT NULL, collection_id VARCHAR(64) NOT NULL, "
                        + "name VARCHAR(16), amount BIGINT NOT NULL DEFAULT 0, PRIMARY KEY (uuid, collection_id))",
                "CREATE TABLE IF NOT EXISTS " + claims + " (uuid VARCHAR(36) NOT NULL, collection_id VARCHAR(64) NOT NULL, "
                        + "tier INT NOT NULL, claimed_at BIGINT NOT NULL, karma BIGINT NOT NULL DEFAULT 0, "
                        + "PRIMARY KEY (uuid, collection_id, tier))",
                "CREATE TABLE IF NOT EXISTS " + dailyTable + " (uuid VARCHAR(36) NOT NULL, day BIGINT NOT NULL, "
                        + "collection_id VARCHAR(64) NOT NULL, amount BIGINT NOT NULL DEFAULT 0, claimed INT NOT NULL DEFAULT 0, "
                        + "PRIMARY KEY (uuid, day, collection_id))");
        db.tryStatement("CREATE INDEX " + amounts + "_board ON " + amounts + " (collection_id, amount)");
        long cutoff = DailyCollections.today() - DAILY_KEEP_DAYS;
        db.run(() -> db.update("DELETE FROM " + dailyTable + " WHERE day < ?", cutoff));
        points = new BalanceStore("collection_points", 0, true);
        points.createTable();
        // The points store comes first, so a claim made while quitting still finds the balance cached.
        plugin.getLifecycle().register(points);
        plugin.getLifecycle().register(this);
        plugin.registerListener(this);
        plugin.registerListener(placed);
        startTasks();
        new CollectionsCommand();
        new CollectionsLeaderboardCommand();
        new CollectionShopCommand();
        new CurrencyCommand("collectionpoints", "collections", this::getPoints, "collection-points", ADMIN);
        new StatsSyncCommand("collectionsadmin", "collections", SYNC, "collections", "Collections",
                this::sync, this::syncAll);
        // Only cached (online) balances: an offline read would block the main thread on the database.
        plugin.getValues().addResolver(() -> List.of("collection_points"),
                (player, key) -> !key.equals("collection_points") || player == null ? null
                        : points.isCached(player.getUniqueId()) ? Numbers.grouped((long) points.get(player.getUniqueId())) : "0");
        plugin.getServerSettings().offer(ServerSetting.COLLECTIONS_SYNC_STATS);
        StatsSync.once("v3:collections-stats-sync", this::syncing, this::syncAll);
        plugin.getStaff().addWipePart(Material.BOOKSHELF, "collections", player -> wipe(player.getUniqueId()));
    }

    @Override
    public void disable() {
        stopTasks();
    }

    @Override
    public void reload() {
        stopTasks();
        daily.reload();
        startTasks();
    }

    private void startTasks() {
        long save = Math.max(10, CollectionsConfig.yaml().getInt("save-interval-seconds", 60)) * 20L;
        saveTask = TaskManager.runTaskTimer(() -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                refresh(player);
            }
            saveAll();
        }, save, save);
        int minutes = CollectionsConfig.yaml().getInt("tier-rewards.remind-interval-minutes", 60);
        if (minutes > 0) {
            long period = minutes * 60L * 20L;
            remindTask = TaskManager.runTaskTimer(() -> {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    remind(player);
                }
            }, period, period);
        }
        // The daily goals change at midnight UTC; checked every 20 seconds.
        dayTask = TaskManager.runTaskTimer(this::checkDay, 400L, 400L);
    }

    private void stopTasks() {
        for (MyScheduledTask task : new MyScheduledTask[]{saveTask, remindTask, dayTask}) {
            if (task != null) {
                task.cancel();
            }
        }
        saveTask = null;
        remindTask = null;
        dayTask = null;
    }

    /** Moves every online player onto a new day's goals once midnight UTC passes. Main thread. */
    private void checkDay() {
        long today = DailyCollections.today();
        if (today == currentDay) {
            return;
        }
        currentDay = today;
        for (Progress progress : online.values()) {
            rollDay(progress, today);
        }
        if (plugin.getConf().feature("collections") && daily.enabled()) {
            for (Player player : Bukkit.getOnlinePlayers()) {
                plugin.getMessages().send(player, "collections.daily-reset");
            }
        }
    }

    /** Saves the old day's daily progress and starts {@code day} with none. */
    private void rollDay(Progress progress, long day) {
        if (progress.getDailyDay() == day) {
            return;
        }
        save(progress);
        progress.getDailyAmounts().clear();
        progress.getDailyClaimed().clear();
        progress.getDailyDirty().clear();
        progress.setDailyDay(day);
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
        if (CollectionsConfig.yaml().getBoolean("tier-rewards.remind-on-join", true)) {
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

    /** Reads a player's amounts, claims and today's daily progress. Blocking; call on the database thread. */
    private Progress read(UUID uuid, String name) {
        Progress progress = new Progress(uuid, name);
        long today = DailyCollections.today();
        progress.setDailyDay(today);
        Database db = plugin.getDatabase();
        db.query("SELECT collection_id, amount FROM " + amounts + " WHERE uuid = ?",
                row -> progress.getAmounts().put(row.getString(1), row.getLong(2)), uuid);
        db.query("SELECT collection_id, tier FROM " + claims + " WHERE uuid = ?",
                row -> progress.getClaimed().add(claimKey(row.getString(1), row.getInt(2))), uuid);
        db.query("SELECT collection_id, amount, claimed FROM " + dailyTable + " WHERE uuid = ? AND day = ?", row -> {
            progress.getDailyAmounts().put(row.getString(1), row.getLong(2));
            if (row.getInt(3) != 0) {
                progress.getDailyClaimed().add(row.getString(1));
            }
            return null;
        }, uuid, today);
        return progress;
    }

    /**
     * A player's progress: the live copy for online players, otherwise a fresh read.
     * Completes on the database thread.
     */
    public CompletableFuture<Progress> progress(UUID uuid, String name) {
        Progress live = online.get(uuid);
        if (live != null) {
            rollDay(live, DailyCollections.today());
            return CompletableFuture.completedFuture(live);
        }
        return plugin.getDatabase().supply(() -> read(uuid, name));
    }

    /** Queues writes for every amount and daily goal that changed since the last save. */
    private void save(Progress progress) {
        List<String> changed = new ArrayList<>(progress.getDirty());
        List<String> dailyChanged = new ArrayList<>(progress.getDailyDirty());
        if (changed.isEmpty() && dailyChanged.isEmpty()) {
            return;
        }
        progress.getDirty().removeAll(changed);
        progress.getDailyDirty().removeAll(dailyChanged);
        Database db = plugin.getDatabase();
        String sql = db.upsert(amounts, new String[]{"uuid", "collection_id"}, new String[]{"name", "amount"});
        List<Object[]> rows = new ArrayList<>(changed.size());
        for (String id : changed) {
            rows.add(new Object[]{progress.getUuid(), id, progress.getName(), progress.amount(id)});
        }
        String dailySql = db.upsert(dailyTable, new String[]{"uuid", "day", "collection_id"}, new String[]{"amount", "claimed"});
        List<Object[]> dailyRows = new ArrayList<>(dailyChanged.size());
        for (String id : dailyChanged) {
            dailyRows.add(new Object[]{progress.getUuid(), progress.getDailyDay(), id, progress.dailyAmount(id),
                    progress.getDailyClaimed().contains(id) ? 1 : 0});
        }
        db.run(() -> {
            for (Object[] row : rows) {
                db.update(sql, row);
            }
            for (Object[] row : dailyRows) {
                db.update(dailySql, row);
            }
        });
    }

    private void saveAll() {
        online.values().forEach(this::save);
    }

    /** Removes a player's collections, claims, daily progress and collection points (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        Progress progress = online.get(uuid);
        if (progress != null) {
            progress.getAmounts().clear();
            progress.getDirty().clear();
            progress.getClaimed().clear();
            progress.getDailyAmounts().clear();
            progress.getDailyClaimed().clear();
            progress.getDailyDirty().clear();
        }
        points.set(uuid, 0);
        boards.clear();
        plugin.getDatabase().run(() -> {
            plugin.getDatabase().update("DELETE FROM " + amounts + " WHERE uuid = ?", uuid);
            plugin.getDatabase().update("DELETE FROM " + claims + " WHERE uuid = ?", uuid);
            plugin.getDatabase().update("DELETE FROM " + dailyTable + " WHERE uuid = ?", uuid);
        });
    }

    // ---- tracking ------------------------------------------------------------------------

    private boolean tracking(Player player, String toggle) {
        return player != null && player.getGameMode() != GameMode.CREATIVE && player.getGameMode() != GameMode.SPECTATOR
                && plugin.getConf().feature("collections") && CollectionsConfig.yaml().getBoolean(toggle, true);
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
        } else if (playerPlaced && !CollectionsConfig.yaml().getBoolean("count-placed-blocks", false)) {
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

    /**
     * Adds to a player's collection and today's matching daily goal, announcing every
     * collection level and daily goal the amount just completed.
     */
    public void add(Player player, String id, long delta) {
        CollectionDefinition definition = CollectionCatalog.get(id);
        Progress progress = online.get(player.getUniqueId());
        if (definition == null || progress == null || delta <= 0) {
            return;
        }
        long before = progress.amount(id);
        long after = progress.getAmounts().merge(id, delta, Long::sum);
        progress.getDirty().add(id);
        addDaily(player, progress, id, delta);
        if (!rewardsEnabled()) {
            return;
        }
        for (int level = definition.tier(before) + 1; level <= definition.tier(after); level++) {
            Reward reward = rewardFor(level);
            plugin.getMessages().send(player, "collections.level-complete", "level", level,
                    "collection", definition.displayName(), "id", id,
                    "karma", reward.karma(), "xp", reward.xp(), "points", reward.points());
        }
    }

    private void addDaily(Player player, Progress progress, String id, long delta) {
        if (!daily.enabled()) {
            return;
        }
        rollDay(progress, DailyCollections.today());
        DailyCollections.Goal goal = daily.goal(progress.getDailyDay(), id);
        if (goal == null) {
            return;
        }
        long before = progress.dailyAmount(id);
        long after = progress.getDailyAmounts().merge(id, delta, Long::sum);
        progress.getDailyDirty().add(id);
        if (before < goal.amount() && after >= goal.amount()) {
            Reward reward = daily.reward();
            plugin.getMessages().send(player, "collections.daily-complete", "goal", goal.name(),
                    "karma", reward.karma(), "xp", reward.xp(), "points", reward.points());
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
        return CollectionsConfig.yaml().getBoolean("tier-rewards.enabled", true);
    }

    private static final long[] DEFAULT_KARMA = {10L, 25L, 50L, 100L, 175L, 275L, 400L, 600L, 900L, 1500L};
    private static final long[] DEFAULT_XP = {10L, 25L, 50L, 100L, 175L, 275L, 400L, 600L, 900L, 1500L};
    private static final long[] DEFAULT_POINTS = {2L, 4L, 6L, 10L, 15L, 20L, 30L, 40L, 55L, 75L};

    /** Karma for claiming {@code level} (1-based); levels past the configured list pay the last entry. */
    public long karmaFor(int level) {
        return perLevel("karma-per-level", DEFAULT_KARMA, level);
    }

    /** What claiming {@code level} (1-based) of any collection pays. */
    public Reward rewardFor(int level) {
        return new Reward(karmaFor(level), perLevel("xp-per-level", DEFAULT_XP, level),
                perLevel("points-per-level", DEFAULT_POINTS, level));
    }

    private long perLevel(String key, long[] defaults, int level) {
        if (level < 1) {
            return 0L;
        }
        String path = "tier-rewards." + key;
        if (CollectionsConfig.yaml().isList(path)) {
            List<Long> list = CollectionsConfig.yaml().getLongList(path);
            return list.isEmpty() ? 0L : Math.max(0L, list.get(Math.min(level, list.size()) - 1));
        }
        return defaults[Math.min(level, defaults.length) - 1];
    }

    /** Whether karma can be paid right now; without it, claims pay their other rewards. */
    private boolean karmaAvailable() {
        return plugin.getKarma() != null && plugin.getConf().feature("karma");
    }

    /** Pays {@code reward} to an online player and returns what was actually paid. Main thread. */
    private Reward pay(Player player, Reward reward) {
        long karma = karmaAvailable() ? reward.karma() : 0L;
        if (karma > 0) {
            plugin.getKarma().add(player.getUniqueId(), karma);
        }
        if (reward.xp() > 0) {
            player.giveExp((int) Math.min(Integer.MAX_VALUE, reward.xp()));
        }
        if (reward.points() > 0) {
            points.deposit(player.getUniqueId(), reward.points());
        }
        return new Reward(karma, reward.xp(), reward.points());
    }

    /** The reward as text, such as {@code 50 karma, 50 XP, 6 collection points}; empty when it pays nothing. */
    public static String describe(Reward reward) {
        List<String> parts = new ArrayList<>();
        if (reward.karma() > 0) {
            parts.add(Lang.text("collections.rewards.karma", "amount", Numbers.grouped(reward.karma())));
        }
        if (reward.xp() > 0) {
            parts.add(Lang.text("collections.rewards.xp", "amount", Numbers.grouped(reward.xp())));
        }
        if (reward.points() > 0) {
            parts.add(Lang.text("collections.rewards.points", "amount", Numbers.grouped(reward.points())));
        }
        return String.join(Lang.text("collections.rewards.separator"), parts);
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

    public int unclaimed(Progress progress, Collection<CollectionDefinition> definitions) {
        int count = 0;
        for (CollectionDefinition definition : definitions) {
            count += unclaimed(progress, definition);
        }
        return count;
    }

    /** Completed daily goals not yet claimed today. */
    public int unclaimedDaily(Progress progress) {
        if (!daily.enabled() || progress.getDailyDay() != DailyCollections.today()) {
            return 0;
        }
        int count = 0;
        for (DailyCollections.Goal goal : daily.goals(progress.getDailyDay())) {
            if (dailyClaimable(progress, goal)) {
                count++;
            }
        }
        return count;
    }

    public boolean dailyClaimable(Progress progress, DailyCollections.Goal goal) {
        return progress.dailyAmount(goal.id()) >= goal.amount() && !progress.getDailyClaimed().contains(goal.id());
    }

    public int unclaimed(Progress progress) {
        return unclaimed(progress, CollectionCatalog.getDefinitions().values()) + unclaimedDaily(progress);
    }

    private void remind(Player player) {
        Progress progress = online.get(player.getUniqueId());
        if (progress == null || !plugin.getConf().feature("collections")) {
            return;
        }
        rollDay(progress, DailyCollections.today());
        int waiting = unclaimed(progress);
        if (waiting <= 0) {
            return;
        }
        String first = DAILY;
        for (CollectionDefinition definition : CollectionCatalog.getDefinitions().values()) {
            if (unclaimed(progress, definition) > 0) {
                first = definition.id();
                break;
            }
        }
        plugin.getMessages().send(player, "collections.remind", "count", waiting, "id", first);
    }

    public enum ClaimResult {
        CLAIMED, DISABLED, LOCKED, ALREADY_CLAIMED
    }

    /** Claims one completed level for an online player and pays its reward. Main thread. */
    public ClaimResult claim(Player player, CollectionDefinition definition, int level) {
        Progress progress = online.get(player.getUniqueId());
        if (!rewardsEnabled()) {
            return ClaimResult.DISABLED;
        }
        if (progress == null || level < 1 || level > definition.levels()
                || progress.amount(definition.id()) < definition.threshold(level)) {
            return ClaimResult.LOCKED;
        }
        if (progress.isClaimed(definition.id(), level)) {
            return ClaimResult.ALREADY_CLAIMED;
        }
        Reward paid = claimLevels(player, progress, List.of(new Level(definition, level)));
        plugin.getMessages().send(player, "collections.claimed", "level", level,
                "collection", definition.displayName(), "rewards", describe(paid),
                "karma", paid.karma(), "xp", paid.xp(), "points", paid.points());
        return ClaimResult.CLAIMED;
    }

    /**
     * Marks {@code levels} claimed, records them in one database task and pays their summed
     * reward. Levels already claimed (a second click finds the key present) are skipped.
     */
    private Reward claimLevels(Player player, Progress progress, List<Level> levels) {
        List<Object[]> rows = new ArrayList<>();
        Reward total = Reward.NONE;
        long now = System.currentTimeMillis();
        boolean karma = karmaAvailable();
        for (Level entry : levels) {
            // The in-memory set is the guard: a second claim finds the key already present.
            if (!progress.getClaimed().add(claimKey(entry.definition().id(), entry.level()))) {
                continue;
            }
            Reward reward = rewardFor(entry.level());
            total = total.plus(reward);
            rows.add(new Object[]{player.getUniqueId(), entry.definition().id(), entry.level(), now, karma ? reward.karma() : 0L});
        }
        if (!rows.isEmpty()) {
            Database db = plugin.getDatabase();
            String sql = db.upsert(claims, new String[]{"uuid", "collection_id", "tier"}, new String[]{"claimed_at", "karma"});
            db.run(() -> {
                for (Object[] row : rows) {
                    db.update(sql, row);
                }
            });
        }
        return pay(player, total);
    }

    /**
     * Claims every completed, unclaimed level of {@code definitions}, and today's completed
     * daily goals when {@code withDaily}, paying the total once. Main thread.
     *
     * @return how many levels and goals were claimed and what they paid
     */
    public Collected collect(Player player, Collection<CollectionDefinition> definitions, boolean withDaily) {
        Progress progress = online.get(player.getUniqueId());
        if (progress == null) {
            return Collected.NONE;
        }
        List<Level> levels = new ArrayList<>();
        if (rewardsEnabled()) {
            for (CollectionDefinition definition : definitions) {
                for (int level = 1; level <= definition.tier(progress.amount(definition.id())); level++) {
                    if (!progress.isClaimed(definition.id(), level)) {
                        levels.add(new Level(definition, level));
                    }
                }
            }
        }
        int count = 0;
        Reward paid = Reward.NONE;
        if (!levels.isEmpty()) {
            paid = claimLevels(player, progress, levels);
            count += levels.size();
        }
        if (withDaily) {
            rollDay(progress, DailyCollections.today());
            List<DailyCollections.Goal> goals = new ArrayList<>();
            if (daily.enabled()) {
                for (DailyCollections.Goal goal : daily.goals(progress.getDailyDay())) {
                    if (dailyClaimable(progress, goal)) {
                        goals.add(goal);
                    }
                }
            }
            if (!goals.isEmpty()) {
                paid = paid.plus(claimDaily(player, progress, goals));
                count += goals.size();
            }
        }
        return new Collected(count, paid);
    }

    /** Claims one completed, unclaimed level of {@code definition}; nothing when it is locked or claimed. */
    public Collected collect(Player player, CollectionDefinition definition, int level) {
        Progress progress = online.get(player.getUniqueId());
        if (!rewardsEnabled() || progress == null || level < 1 || level > definition.levels()
                || progress.amount(definition.id()) < definition.threshold(level) || progress.isClaimed(definition.id(), level)) {
            return Collected.NONE;
        }
        return new Collected(1, claimLevels(player, progress, List.of(new Level(definition, level))));
    }

    /** Claims one completed daily goal for an online player. Main thread. */
    public ClaimResult claimDaily(Player player, DailyCollections.Goal goal) {
        Progress progress = online.get(player.getUniqueId());
        if (progress == null || !daily.enabled()) {
            return ClaimResult.DISABLED;
        }
        rollDay(progress, DailyCollections.today());
        if (daily.goal(progress.getDailyDay(), goal.id()) == null || progress.dailyAmount(goal.id()) < goal.amount()) {
            return ClaimResult.LOCKED;
        }
        if (progress.getDailyClaimed().contains(goal.id())) {
            return ClaimResult.ALREADY_CLAIMED;
        }
        Reward paid = claimDaily(player, progress, List.of(goal));
        plugin.getMessages().send(player, "collections.daily-claimed", "goal", goal.name(), "rewards", describe(paid),
                "karma", paid.karma(), "xp", paid.xp(), "points", paid.points());
        return ClaimResult.CLAIMED;
    }

    private Reward claimDaily(Player player, Progress progress, List<DailyCollections.Goal> goals) {
        Reward total = Reward.NONE;
        for (DailyCollections.Goal goal : goals) {
            if (progress.getDailyClaimed().add(goal.id())) {
                progress.getDailyDirty().add(goal.id());
                total = total.plus(daily.reward());
            }
        }
        save(progress);
        return pay(player, total);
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

    /** Karma, experience points and collection points. */
    public record Reward(long karma, long xp, long points) {
        public static final Reward NONE = new Reward(0L, 0L, 0L);

        public Reward plus(Reward other) {
            return new Reward(karma + other.karma, xp + other.xp, points + other.points);
        }
    }

    /** What a bulk claim took: how many levels and daily goals, and their total reward. */
    public record Collected(int count, Reward reward) {
        public static final Collected NONE = new Collected(0, Reward.NONE);
    }

    private record Level(CollectionDefinition definition, int level) {
    }

    @Getter
    @RequiredArgsConstructor
    private static final class CachedBoard {
        private final long at;
        private final List<Ranked> rows;
    }

    /** One player's amounts, claimed levels and today's daily progress. */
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
        /** The UTC epoch day the daily maps below belong to. */
        @lombok.Setter
        private volatile long dailyDay;
        /** Amounts gathered toward each of the day's goals, by collection id. */
        private final Map<String, Long> dailyAmounts = new ConcurrentHashMap<>();
        private final Set<String> dailyClaimed = ConcurrentHashMap.newKeySet();
        private final Set<String> dailyDirty = ConcurrentHashMap.newKeySet();

        public long amount(String id) {
            return amounts.getOrDefault(id, 0L);
        }

        public long dailyAmount(String id) {
            return dailyAmounts.getOrDefault(id, 0L);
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
