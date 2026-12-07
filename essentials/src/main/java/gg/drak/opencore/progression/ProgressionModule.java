package gg.drak.opencore.progression;

import gg.drak.opencore.leaderboards.Board;
import gg.drak.opencore.leaderboards.LeaderboardsModule;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.core.PlayerLifecycle;
import gg.drak.opencore.database.Database;
import gg.drak.opencore.placeholders.PlayerValues;
import gg.drak.opencore.server.ServerSetting;
import gg.drak.opencore.stats.StatsModule;
import gg.drak.opencore.stats.VanillaStats;
import gg.drak.opencore.statsync.StatsSync;
import gg.drak.opencore.statsync.StatsSyncCommand;
import gg.drak.opencore.util.Numbers;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.DoubleUnaryOperator;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Progression: cosmetic stars and skills, with no gameplay effect.
 *
 * <p>Every {@link ProgressionStat} is worth its amount times its weight in XP, and the
 * total XP gives the star level through {@link StarsFormula}; stars are never stored.
 * Categories vanilla already totals (kills, fishing, distances...) are read from the
 * player's statistics, block counts come from {@code /stats}, and the rest are counted
 * here. Skills only ever count here.
 *
 * <p>Each player has one row holding every category's amount and every skill's XP. Online
 * players' rows are rewritten on quit and every {@code progression.save-interval-seconds},
 * so boards rank offline players with one query, and the weighted total is computed in
 * that query so a weight change applies to everyone at once. Staff changes to a category
 * that is read from elsewhere are kept as an adjustment on top of the source.
 *
 * <p>With {@code progression-sync-stats} on, the categories OpenCore counts or reads from
 * {@code /stats} are floored at the player's vanilla statistics, using 2.x's mapping
 * (blocks mined and placed, items crafted and picked up, games quit), so history from
 * before OpenCore counted is included. The floor is refreshed on join and at each save;
 * staff adjustments still apply on top of it.
 */
public final class ProgressionModule implements Module, PlayerLifecycle.PlayerData, Listener {
    /** Change players' progression XP with {@code /progression exp set|add|remove}. */
    public static final String ADMIN = "opencore.commands.progression.admin";
    /** Sync players' progression with {@code /progressionadmin}. */
    public static final String SYNC = "opencore.commands.progressionadmin.default";
    private static final String FEATURE = "progression";
    /** Categories not read from vanilla that a sync floors at a vanilla statistic. */
    private static final Set<ProgressionStat> FLOORED = EnumSet.of(ProgressionStat.BROKEN_BLOCKS,
            ProgressionStat.PLACED_BLOCKS, ProgressionStat.ITEMS_CRAFTED, ProgressionStat.ITEMS_PICKED_UP,
            ProgressionStat.LEAVES);

    private final OpenCore plugin = OpenCore.getInstance();
    private final Database db = OpenCore.getInstance().getDatabase();
    private final StatsModule stats = OpenCore.getInstance().getStats();
    private final Map<UUID, Tracked> tracked = new ConcurrentHashMap<>();
    private String table;
    private String adjustTable;
    private MyScheduledTask saveTask;
    private MyScheduledTask starTask;

    @Override
    public void enable() {
        table = db.table("progression");
        adjustTable = db.table("progression_adjust");
        StringBuilder columns = new StringBuilder();
        for (ProgressionStat stat : ProgressionStat.values()) {
            columns.append(", ").append(stat.key()).append(" DOUBLE NOT NULL DEFAULT 0");
        }
        for (Skill skill : Skill.values()) {
            columns.append(", ").append(skill.column()).append(" DOUBLE NOT NULL DEFAULT 0");
        }
        db.schema(
                "CREATE TABLE IF NOT EXISTS " + table + " (uuid VARCHAR(36) NOT NULL PRIMARY KEY, name VARCHAR(16)"
                        + columns + ", last_star BIGINT NOT NULL DEFAULT -1, updated BIGINT NOT NULL DEFAULT 0)",
                "CREATE TABLE IF NOT EXISTS " + adjustTable + " (uuid VARCHAR(36) NOT NULL, stat VARCHAR(32) NOT NULL, "
                        + "amount DOUBLE NOT NULL DEFAULT 0, PRIMARY KEY (uuid, stat))");
        // Ahead of /stats, so a quit's snapshot still reads its in-memory block counters.
        plugin.getLifecycle().registerFirst(this);
        plugin.registerListener(this);
        long interval = Math.max(30, plugin.getConf().integer("progression.save-interval-seconds", 300)) * 20L;
        saveTask = TaskManager.runTaskTimer(this::refreshOnline, interval, interval);
        starTask = TaskManager.runTaskTimer(this::checkStars, 100L, 100L);
        new ProgressionCommand();
        new ProgressionBoardCommand();
        new StatsSyncCommand("progressionadmin", FEATURE, SYNC, "progression", "Progression", this::sync, this::syncAll);
        plugin.getServerSettings().offer(ServerSetting.PROGRESSION_SYNC_STATS);
        StatsSync.once("v3:progression-stats-sync", this::syncing, this::syncAll);
        registerHooks();
    }

    /** Stars in chat, placeholders, {@code /stats} and the leaderboards; a stats wipe also resets progression. */
    private void registerHooks() {
        plugin.getChat().addToken("stars", this::chatPrefix);
        // star_exp_<category> is open-ended, so progression values are matched by prefix.
        plugin.getValues().addResolver(ProgressionModule::placeholderNames, (player, key) -> key.startsWith("star") ? placeholder(player, key) : null);
        plugin.getStats().addMenuValue("stars", player -> String.valueOf(stars(profile(player))));
        plugin.getStats().addWipeListener(this::wipe);
        plugin.getLeaderboards().addSource(Board.STARS, new LeaderboardsModule.Source() {
            @Override
            public void snapshot(Player player) {
                ProgressionModule.this.snapshot(player);
            }

            @Override
            public List<StatsModule.Ranked> top(int size) {
                return ProgressionModule.this.top(null, size);
            }

            @Override
            public String format(double value) {
                return "★ " + StarsFormula.starsFromTotalXp(value);
            }
        });
    }

    @Override
    public void disable() {
        if (saveTask != null) {
            saveTask.cancel();
            saveTask = null;
        }
        if (starTask != null) {
            starTask.cancel();
            starTask = null;
        }
    }

    // ---- player data -------------------------------------------------------------------

    @Override
    public void load(UUID uuid, String name) {
        Tracked data = new Tracked();
        List<String> columns = new ArrayList<>();
        List<ProgressionStat> counted = new ArrayList<>();
        for (ProgressionStat stat : ProgressionStat.values()) {
            if (stat.counted()) {
                counted.add(stat);
                columns.add(stat.key());
            }
        }
        for (Skill skill : Skill.values()) {
            columns.add(skill.column());
        }
        columns.add("last_star");
        db.query("SELECT stat, amount FROM " + adjustTable + " WHERE uuid = ?", row -> {
            ProgressionStat stat = ProgressionStat.byKey(row.getString(1));
            if (stat != null) {
                data.adjustments.put(stat, row.getDouble(2));
            }
            return null;
        }, uuid);
        db.queryOne("SELECT " + String.join(", ", columns) + " FROM " + table + " WHERE uuid = ?", row -> {
            int index = 1;
            for (ProgressionStat stat : counted) {
                // The column holds the shown amount, which includes any staff adjustment.
                data.counters.put(stat, row.getDouble(index++) - data.adjustments.getOrDefault(stat, 0.0D));
            }
            for (Skill skill : Skill.values()) {
                data.skills.put(skill, row.getDouble(index++));
            }
            data.lastStar = row.getLong(index);
            return null;
        }, uuid);
        tracked.put(uuid, data);
    }

    @Override
    public void joined(Player player) {
        Tracked data = tracked.get(player.getUniqueId());
        if (data != null) {
            refreshFloor(player, data);
            // Nothing is earned while offline, so stars gained on join (a first join, or a
            // sync raising the floor) start the count without an announcement.
            data.lastStar = Math.max(data.lastStar, stars(profile(player)));
        }
    }

    @Override
    public void unload(Player player) {
        snapshot(player);
        tracked.remove(player.getUniqueId());
    }

    private static final class Tracked {
        private final Map<ProgressionStat, Double> counters = new ConcurrentHashMap<>();
        private final Map<ProgressionStat, Double> adjustments = new ConcurrentHashMap<>();
        private final Map<Skill, Double> skills = new ConcurrentHashMap<>();
        /** Each floored category's vanilla figure when last read. */
        private final Map<ProgressionStat, Double> floor = new ConcurrentHashMap<>();
        private volatile long lastStar = -1;
    }

    // ---- values ------------------------------------------------------------------------

    public double weight(ProgressionStat stat) {
        double value = plugin.getFiles().get("progression.yml").getDouble("weights." + stat.key(), stat.getDefaultWeight());
        return Double.isFinite(value) && value >= 0 ? value : stat.getDefaultWeight();
    }

    public double skillXpPerLevel() {
        return plugin.getConf().decimal("progression.skill-xp-per-level", 1000.0D);
    }

    public double totalXp(Profile profile) {
        double total = 0;
        for (ProgressionStat stat : ProgressionStat.values()) {
            total += profile.amount(stat) * weight(stat);
        }
        return total;
    }

    public long stars(Profile profile) {
        return StarsFormula.starsFromTotalXp(totalXp(profile));
    }

    public int skillLevel(Profile profile, Skill skill) {
        double perLevel = skillXpPerLevel();
        return perLevel <= 0 ? 0 : (int) (profile.skillXp(skill) / perLevel);
    }

    /**
     * The player's progression. Online players are read live; anyone else is read from
     * their saved row, which blocks, so call it off the main thread for offline players.
     */
    public Profile profile(OfflinePlayer player) {
        Player online = player.getPlayer();
        Tracked data = online == null ? null : tracked.get(online.getUniqueId());
        if (data != null) {
            return live(online, data);
        }
        return db.supply(() -> stored(player.getUniqueId(), player.getName())).join();
    }

    private Profile live(Player player, Tracked data) {
        Map<ProgressionStat, Double> amounts = new EnumMap<>(ProgressionStat.class);
        for (ProgressionStat stat : ProgressionStat.values()) {
            amounts.put(stat, Math.max(0, source(player, data, stat) + data.adjustments.getOrDefault(stat, 0.0D)));
        }
        Map<Skill, Double> skills = new EnumMap<>(Skill.class);
        skills.putAll(data.skills);
        return new Profile(player.getUniqueId(), player.getName(), amounts, skills);
    }

    private double source(Player player, Tracked data, ProgressionStat stat) {
        double own = ownSource(player, data, stat);
        Double floor = floored(stat) ? data.floor.get(stat) : null;
        return floor == null ? own : Math.max(own, floor);
    }

    private double ownSource(Player player, Tracked data, ProgressionStat stat) {
        if (stat.counted()) {
            return data.counters.getOrDefault(stat, 0.0D);
        }
        if (stat.getStatsCounter() != null) {
            return stats == null ? 0 : stats.counter(player.getUniqueId(), stat.getStatsCounter());
        }
        long sum = 0;
        for (org.bukkit.Statistic statistic : stat.getVanilla()) {
            sum += PlayerValues.stat(player, statistic);
        }
        return (double) sum / stat.getDivisor();
    }

    /** A saved row as a profile. Database thread. */
    private Profile stored(UUID uuid, String fallbackName) {
        Map<ProgressionStat, Double> amounts = new EnumMap<>(ProgressionStat.class);
        Map<Skill, Double> skills = new EnumMap<>(Skill.class);
        String[] name = {fallbackName};
        db.queryOne("SELECT * FROM " + table + " WHERE uuid = ?", row -> {
            for (ProgressionStat stat : ProgressionStat.values()) {
                amounts.put(stat, row.getDouble(stat.key()));
            }
            for (Skill skill : Skill.values()) {
                skills.put(skill, row.getDouble(skill.column()));
            }
            if (row.getString("name") != null) {
                name[0] = row.getString("name");
            }
            return null;
        }, uuid);
        return new Profile(uuid, name[0], amounts, skills);
    }

    // ---- vanilla statistics ------------------------------------------------------------

    /** Whether progression is floored at players' vanilla statistics ({@code progression-sync-stats}). */
    public boolean syncing() {
        return plugin.getServerSettings().enabled(ServerSetting.PROGRESSION_SYNC_STATS);
    }

    private boolean floored(ProgressionStat stat) {
        return FLOORED.contains(stat) && syncing();
    }

    /** Every category vanilla keeps a figure for, by 2.x's mapping. Chat messages and joins have none. */
    public static Map<ProgressionStat, Double> fromVanilla(VanillaStats stats) {
        Map<ProgressionStat, Double> values = new EnumMap<>(ProgressionStat.class);
        values.put(ProgressionStat.BROKEN_BLOCKS, (double) stats.sum(VanillaStats.Typed.MINED));
        values.put(ProgressionStat.PLACED_BLOCKS, (double) stats.sum(VanillaStats.Typed.USED, org.bukkit.Material::isBlock));
        values.put(ProgressionStat.ITEMS_CRAFTED, (double) stats.sum(VanillaStats.Typed.CRAFTED));
        values.put(ProgressionStat.ITEMS_PICKED_UP, (double) stats.sum(VanillaStats.Typed.PICKED_UP));
        values.put(ProgressionStat.LEAVES, (double) stats.get(VanillaStats.Custom.LEAVE_GAME));
        values.put(ProgressionStat.KILLS, (double) stats.get(VanillaStats.Custom.PLAYER_KILLS));
        values.put(ProgressionStat.MOB_KILLS, (double) stats.get(VanillaStats.Custom.MOB_KILLS));
        values.put(ProgressionStat.FISH_CAUGHT, (double) stats.get(VanillaStats.Custom.FISH_CAUGHT));
        values.put(ProgressionStat.ITEMS_ENCHANTED, (double) stats.get(VanillaStats.Custom.ENCHANT_ITEM));
        values.put(ProgressionStat.ITEMS_DROPPED, (double) stats.get(VanillaStats.Custom.DROP));
        values.put(ProgressionStat.ELYTRA_FLIGHT, stats.get(VanillaStats.Custom.AVIATE_ONE_CM) / 100.0D);
        values.put(ProgressionStat.WALKING,
                (stats.get(VanillaStats.Custom.WALK_ONE_CM) + stats.get(VanillaStats.Custom.SPRINT_ONE_CM)) / 100.0D);
        values.put(ProgressionStat.SWIMMING, stats.get(VanillaStats.Custom.SWIM_ONE_CM) / 100.0D);
        return values;
    }

    /** Re-reads the floored categories' vanilla figures when syncing. Main thread. */
    private void refreshFloor(Player player, Tracked data) {
        if (!syncing()) {
            return;
        }
        Map<ProgressionStat, Double> vanilla = fromVanilla(VanillaStats.of(player));
        for (ProgressionStat stat : FLOORED) {
            data.floor.put(stat, vanilla.get(stat));
        }
    }

    /**
     * Refreshes each online player's floor and writes their row, one player per tick so the
     * statistic sums never pile into a single tick.
     */
    private void refreshOnline() {
        long delay = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            TaskManager.runTaskLater(player, () -> {
                Tracked data = tracked.get(player.getUniqueId());
                if (player.isOnline() && data != null) {
                    refreshFloor(player, data);
                    snapshot(player);
                }
            }, ++delay);
        }
    }

    /**
     * Raises one player's progression to their vanilla statistics: live when online, else
     * their saved row from their stats file. Applies even with syncing off.
     */
    public CompletableFuture<StatsSync.Result> sync(OfflinePlayer target) {
        Player player = target.getPlayer();
        Tracked data = player == null ? null : tracked.get(player.getUniqueId());
        if (data != null) {
            syncLive(player, data);
            return CompletableFuture.completedFuture(StatsSync.Result.of(1, 0, true));
        }
        UUID uuid = target.getUniqueId();
        String name = target.getName();
        boolean folder = VanillaStats.folder() != null;
        return db.supply(() -> {
            boolean synced = syncSaved(uuid, name);
            return StatsSync.Result.of(synced ? 1 : 0, synced ? 0 : 1, folder);
        });
    }

    /** Syncs every online player live, then everyone else's saved row from their stats file. Main thread. */
    public CompletableFuture<StatsSync.Result> syncAll() {
        int live = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            Tracked data = tracked.get(player.getUniqueId());
            if (data != null) {
                syncLive(player, data);
                live++;
            }
        }
        Map<UUID, String> saved = new LinkedHashMap<>();
        for (UUID uuid : VanillaStats.savedPlayers()) {
            if (!tracked.containsKey(uuid)) {
                saved.put(uuid, Bukkit.getOfflinePlayer(uuid).getName());
            }
        }
        int synced = live;
        boolean folder = VanillaStats.folder() != null;
        return db.supply(() -> {
            int done = 0;
            for (Map.Entry<UUID, String> entry : saved.entrySet()) {
                if (syncSaved(entry.getKey(), entry.getValue())) {
                    done++;
                }
            }
            return StatsSync.Result.of(synced + done, saved.size() - done, folder);
        });
    }

    /**
     * Raises the counted categories to vanilla and refreshes the floor. Stars this adds are
     * not announced as a level up.
     */
    private void syncLive(Player player, Tracked data) {
        Map<ProgressionStat, Double> vanilla = fromVanilla(VanillaStats.of(player));
        for (ProgressionStat stat : FLOORED) {
            if (stat.counted()) {
                data.counters.merge(stat, vanilla.get(stat), Math::max);
            }
        }
        refreshFloor(player, data);
        if (data.lastStar >= 0) {
            data.lastStar = Math.max(data.lastStar, stars(live(player, data)));
        }
        snapshot(player);
    }

    /** Raises an offline player's saved row to their stats file. Database thread; false without a file. */
    private boolean syncSaved(UUID uuid, String name) {
        Optional<VanillaStats> stats = VanillaStats.read(uuid);
        if (stats.isEmpty()) {
            return false;
        }
        Map<ProgressionStat, Double> vanilla = fromVanilla(stats.get());
        Map<ProgressionStat, Double> current = new EnumMap<>(ProgressionStat.class);
        String[] known = {name};
        db.queryOne("SELECT * FROM " + table + " WHERE uuid = ?", row -> {
            for (ProgressionStat stat : vanilla.keySet()) {
                current.put(stat, row.getDouble(stat.key()));
            }
            if (known[0] == null) {
                known[0] = row.getString("name");
            }
            return null;
        }, uuid);
        List<String> columns = new ArrayList<>(List.of("name"));
        List<Object> params = new ArrayList<>(List.of(uuid, known[0] == null ? "" : known[0]));
        vanilla.forEach((stat, value) -> {
            columns.add(stat.key());
            params.add(Math.max(value, current.getOrDefault(stat, 0.0D)));
        });
        db.update(db.upsert(table, new String[]{"uuid"}, columns.toArray(String[]::new)), params.toArray());
        return true;
    }

    // ---- saving ------------------------------------------------------------------------

    private void snapshotOnline() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            snapshot(player);
        }
    }

    /** Writes the player's current progression to their row. Main thread. */
    public void snapshot(Player player) {
        Tracked data = tracked.get(player.getUniqueId());
        if (data == null) {
            return;
        }
        Profile profile = live(player, data);
        List<String> columns = new ArrayList<>(List.of("name"));
        List<Object> params = new ArrayList<>(List.of(player.getUniqueId(), player.getName()));
        for (ProgressionStat stat : ProgressionStat.values()) {
            columns.add(stat.key());
            params.add(profile.amount(stat));
        }
        for (Skill skill : Skill.values()) {
            columns.add(skill.column());
            params.add(profile.skillXp(skill));
        }
        columns.add("last_star");
        params.add(data.lastStar);
        columns.add("updated");
        params.add(System.currentTimeMillis());
        String sql = db.upsert(table, new String[]{"uuid"}, columns.toArray(String[]::new));
        Object[] values = params.toArray();
        db.run(() -> db.update(sql, values));
    }

    // ---- counting ----------------------------------------------------------------------

    private void count(Player player, ProgressionStat stat, double amount) {
        Tracked data = tracked.get(player.getUniqueId());
        if (data != null && amount > 0) {
            data.counters.merge(stat, amount, Double::sum);
        }
    }

    private void train(Player player, Skill skill) {
        Tracked data = tracked.get(player.getUniqueId());
        if (data != null && skill != null) {
            data.skills.merge(skill, 1.0D, Double::sum);
        }
    }

    private boolean counts(Player player) {
        return player != null && plugin.getConf().feature(FEATURE)
                && player.getGameMode() != GameMode.CREATIVE && player.getGameMode() != GameMode.SPECTATOR;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onJoin(PlayerJoinEvent event) {
        if (plugin.getConf().feature(FEATURE)) {
            count(event.getPlayer(), ProgressionStat.JOINS, 1);
        }
    }

    /** Before the lifecycle's MONITOR unload, which saves the row this adds to. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onQuit(PlayerQuitEvent event) {
        if (plugin.getConf().feature(FEATURE)) {
            count(event.getPlayer(), ProgressionStat.LEAVES, 1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        if (plugin.getConf().feature(FEATURE)) {
            count(event.getPlayer(), ProgressionStat.CHAT_MESSAGES, 1);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (counts(event.getPlayer())) {
            train(event.getPlayer(), Skill.forBreak(event.getBlock().getType()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (counts(event.getPlayer())) {
            train(event.getPlayer(), Skill.forPlace(event.getBlockPlaced().getType()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        Player killer = entity.getKiller();
        if (counts(killer)) {
            boolean archery = entity.getLastDamageCause() instanceof EntityDamageByEntityEvent damage
                    && damage.getDamager() instanceof Projectile projectile && projectile.getShooter() instanceof Player;
            train(killer, archery ? Skill.ARCHERY : Skill.COMBAT);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        if (event.getState() == PlayerFishEvent.State.CAUGHT_FISH && counts(event.getPlayer())) {
            train(event.getPlayer(), Skill.FISHING);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent event) {
        if (counts(event.getEnchanter())) {
            train(event.getEnchanter(), Skill.ENCHANTING);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        if (event.getWhoClicked() instanceof Player player && counts(player)
                && !event.getRecipe().getResult().getType().isAir()) {
            count(player, ProgressionStat.ITEMS_CRAFTED, 1);
            train(player, Skill.CRAFTING);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent event) {
        if (event.getEntity() instanceof Player player && counts(player)) {
            count(player, ProgressionStat.ITEMS_PICKED_UP, event.getItem().getItemStack().getAmount());
        }
    }

    // ---- star-ups ----------------------------------------------------------------------

    /**
     * Vanilla statistics change without an event OpenCore sees, so new stars are found
     * by polling online players rather than on each gain.
     */
    private void checkStars() {
        if (!plugin.getConf().feature(FEATURE)) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            Tracked data = tracked.get(player.getUniqueId());
            if (data == null) {
                continue;
            }
            long stars = stars(live(player, data));
            if (data.lastStar < 0) {
                // No baseline yet (a wipe cleared it): start from here without announcing.
                data.lastStar = stars;
            } else if (stars > data.lastStar) {
                data.lastStar = stars;
                plugin.getMessages().send(player, "progression.star-up", "stars", stars);
                player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0F, 1.0F);
            } else if (stars < data.lastStar) {
                // Weights went down or staff removed XP; announce again only on stars above this.
                data.lastStar = stars;
            }
        }
    }

    // ---- staff changes -----------------------------------------------------------------

    /**
     * Sets a category to {@code change(current)}, never below zero, and completes with the
     * new amount. Categories read from vanilla or {@code /stats}, and those floored at
     * vanilla by a sync, keep the difference as an adjustment on top of their source.
     */
    public CompletableFuture<Double> modify(OfflinePlayer target, ProgressionStat stat, DoubleUnaryOperator change) {
        Player online = target.getPlayer();
        Tracked data = online == null ? null : tracked.get(online.getUniqueId());
        if (data != null) {
            double base = source(online, data, stat);
            double adjustment = data.adjustments.getOrDefault(stat, 0.0D);
            double next = Math.max(0, change.applyAsDouble(Math.max(0, base + adjustment)));
            if (stat.counted() && !floored(stat)) {
                data.counters.put(stat, next - adjustment);
            } else {
                data.adjustments.put(stat, next - base);
                saveAdjustment(online.getUniqueId(), stat, next - base);
            }
            snapshot(online);
            return CompletableFuture.completedFuture(next);
        }
        UUID uuid = target.getUniqueId();
        String name = target.getName();
        return db.supply(() -> {
            double current = db.queryOne("SELECT " + stat.key() + " FROM " + table + " WHERE uuid = ?",
                    row -> row.getDouble(1), uuid).orElse(0.0D);
            double next = Math.max(0, change.applyAsDouble(current));
            if (!stat.counted() || floored(stat)) {
                double adjustment = db.queryOne("SELECT amount FROM " + adjustTable + " WHERE uuid = ? AND stat = ?",
                        row -> row.getDouble(1), uuid, stat.key()).orElse(0.0D);
                db.update(db.upsert(adjustTable, new String[]{"uuid", "stat"}, new String[]{"amount"}),
                        uuid, stat.key(), adjustment + next - current);
            }
            db.update(db.upsert(table, new String[]{"uuid"}, new String[]{"name", stat.key()}), uuid, name, next);
            return next;
        });
    }

    private void saveAdjustment(UUID uuid, ProgressionStat stat, double amount) {
        db.run(() -> db.update(db.upsert(adjustTable, new String[]{"uuid", "stat"}, new String[]{"amount"}),
                uuid, stat.key(), amount));
    }

    /** Resets a player's counted categories, skills and adjustments (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        Tracked data = tracked.get(uuid);
        if (data != null) {
            data.counters.clear();
            data.adjustments.clear();
            data.skills.clear();
            data.floor.clear();
            data.lastStar = -1;
        }
        db.run(() -> {
            db.update("DELETE FROM " + table + " WHERE uuid = ?", uuid);
            db.update("DELETE FROM " + adjustTable + " WHERE uuid = ?", uuid);
        });
    }

    // ---- boards ------------------------------------------------------------------------

    /**
     * The top {@code limit} players by a category, or by total XP when {@code stat} is
     * null. Database thread or async.
     */
    public List<StatsModule.Ranked> top(ProgressionStat stat, int limit) {
        String value = stat == null ? weightedSql() : stat.key();
        return db.query("SELECT uuid, name, " + value + " AS score FROM " + table
                        + " WHERE " + value + " > 0 ORDER BY score DESC LIMIT ?",
                row -> new StatsModule.Ranked(UUID.fromString(row.getString(1)), row.getString(2), row.getDouble(3)), limit);
    }

    /** Writes online players' rows, then reads a board. Main thread. */
    public CompletableFuture<List<StatsModule.Ranked>> board(ProgressionStat stat, int limit) {
        snapshotOnline();
        return db.supply(() -> top(stat, limit));
    }

    private String weightedSql() {
        List<String> terms = new ArrayList<>();
        for (ProgressionStat stat : ProgressionStat.values()) {
            terms.add(stat.key() + " * " + weight(stat));
        }
        return "(" + String.join(" + ", terms) + ")";
    }

    // ---- display -----------------------------------------------------------------------

    /** The {@code %stars%} chat prefix, or empty when chat stars are off. */
    public String chatPrefix(Player player) {
        if (!plugin.getConf().feature(FEATURE) || !plugin.getConf().bool("progression.chat-stars-enabled", true)) {
            return "";
        }
        return plugin.getMessages().raw("progression.chat-prefix", "stars", stars(profile(player)));
    }

    /**
     * {@code star_emoji}, {@code star_level}, {@code star_exp}, {@code star_exp_<category>}
     * and {@code stars} (the chat prefix), or null for any other name.
     */
    public String placeholder(OfflinePlayer player, String key) {
        if (key.equals("star_emoji")) {
            return plugin.getMessages().raw("progression.star-emoji");
        }
        if (!key.equals("stars") && !key.equals("star_level") && !key.startsWith("star_exp")) {
            return null;
        }
        if (player == null) {
            return key.equals("stars") ? "" : "0";
        }
        if (key.equals("stars")) {
            Player online = player.getPlayer();
            return online == null ? "" : chatPrefix(online);
        }
        if (key.startsWith("star_exp_")) {
            ProgressionStat stat = ProgressionStat.byKey(key.substring("star_exp_".length()));
            return stat == null ? null : format(profile(player).amount(stat));
        }
        Profile profile = profile(player);
        return switch (key) {
            case "star_level" -> String.valueOf(stars(profile));
            case "star_exp" -> format(totalXp(profile));
            default -> null;
        };
    }

    private static List<String> placeholderNames() {
        List<String> names = new ArrayList<>(List.of("stars", "star_emoji", "star_level", "star_exp"));
        for (ProgressionStat stat : ProgressionStat.values()) {
            names.add("star_exp_" + stat.key());
        }
        return names;
    }

    public static String format(double value) {
        if (Math.abs(value - Math.rint(value)) < 0.001D) {
            return Numbers.grouped((long) Math.rint(value));
        }
        return String.format(Locale.ROOT, "%,.1f", value);
    }
}
