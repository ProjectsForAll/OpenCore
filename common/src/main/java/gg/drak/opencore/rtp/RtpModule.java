package gg.drak.opencore.rtp;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.integration.Integrations;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.util.Durations;
import gg.drak.opencore.util.StoredLocation;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.function.Consumer;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.permissions.PermissionAttachmentInfo;

/**
 * Random teleport: {@code /rtp}, first-join RTP, respawn RTP and RTP zones. Destinations
 * come from {@code donutrtpconfig.yml}; each can be switched off there, and the three
 * standard ones also by their {@code rtp.<world>} feature in {@code features.yml}.
 *
 * <p>Every destination is split into four {@link Quadrant}s at its center. {@code /rtp}
 * lands in the quadrant the player picks; RTPs with no menu pick one at random.
 */
public final class RtpModule implements Module, Listener {
    public static final String BYPASS_COOLDOWN = "opencore.rtp.bypass-cooldown";
    public static final String BYPASS_RESPAWN = "opencore.rtp.respawn.bypass";
    public static final String BYPASS_CHARGES = "opencore.rtp.bypass-charges";
    private static final String CHARGES_PREFIX = "opencore.rtp.charges.max.";

    private final OpenCore plugin = OpenCore.getInstance();
    private final Map<String, RtpWorld> worlds = new LinkedHashMap<>();
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();
    /** /rtp charges spent per player; kept across relogs, cleared by a restart. */
    private final Map<UUID, Charges> charges = new ConcurrentHashMap<>();
    /** Pre-found safe spots for respawn RTP, so a respawn can land instantly. */
    private final Map<String, Deque<Location>> respawnPool = new ConcurrentHashMap<>();
    private RtpZones zones;
    private LastLocations lastLocations;
    private MyScheduledTask task;

    @Override
    public void enable() {
        loadWorlds();
        plugin.registerListener(this);
        lastLocations = new LastLocations(this);
        lastLocations.enable();
        new RtpCommand();
        zones = new RtpZones();
        zones.enable();
        task = TaskManager.runTaskTimer(this::topUpRespawnPool, 200L, 200L);
    }

    @Override
    public void disable() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        if (zones != null) {
            zones.disable();
        }
    }

    @Override
    public void reload() {
        loadWorlds();
        respawnPool.clear();
        zones.reload();
    }

    private void loadWorlds() {
        worlds.clear();
        var config = plugin.getFiles().get("donutrtpconfig.yml");
        for (String key : config.getKeys(false)) {
            ConfigurationSection section = config.getConfigurationSection(key);
            if (section != null && section.contains("world-name")) {
                worlds.put(key, RtpWorld.from(key, section));
            }
        }
    }

    List<RtpWorld> worlds() {
        return List.copyOf(worlds.values());
    }

    RtpWorld world(String key) {
        return key == null ? null : worlds.get(key);
    }

    /** Whether any destination is in the world named {@code worldName}. */
    boolean isDestination(String worldName) {
        return worlds.values().stream().anyMatch(world -> world.worldName().equals(worldName));
    }

    /**
     * Where the player last was in {@code world}. Null when they have not been there, and
     * while they are in it, since that is where they already are.
     */
    StoredLocation lastLocation(Player player, RtpWorld world) {
        return player.getWorld().equals(world.world()) ? null : lastLocations.get(player, world.worldName());
    }

    /**
     * Warmup teleport back to {@link #lastLocation}, or the closest safe spot to it. It is not
     * a random teleport, so it needs no charge and ignores the cooldown.
     */
    void returnToLast(Player player, RtpWorld world, StoredLocation last) {
        Location spot = last.toLocation();
        if (spot == null || !available(world)) {
            plugin.getMessages().send(player, "rtp.world-disabled");
            return;
        }
        SafeLocationFinder.near(spot).whenComplete((location, error) -> TaskManager.runTask(player, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (error != null || location == null) {
                plugin.getMessages().send(player, "rtp.last-location-unsafe");
                return;
            }
            plugin.getTeleports().teleport(player, () -> location, "rtp.returned");
        }));
    }

    /** Forgets every last location stored for a player (used by {@code /wipe}). */
    public void wipeLastLocations(UUID uuid) {
        lastLocations.wipe(uuid);
    }

    /** Whether players may RTP to {@code world} right now. */
    boolean available(RtpWorld world) {
        if (world == null || !world.enabled() || world.world() == null) {
            return false;
        }
        String feature = world.featureKey();
        return feature == null || plugin.getConf().feature(feature);
    }

    CompletableFuture<Location> find(RtpWorld world, Quadrant quadrant) {
        return SafeLocationFinder.find(world, quadrant, Math.max(1, plugin.getConf().integer("rtp.max-attempts", 25)));
    }

    /** A spot in one of the four quadrants, chosen at random, for RTPs that offer no choice. */
    CompletableFuture<Location> find(RtpWorld world) {
        return find(world, Quadrant.random());
    }

    /** Players currently standing in {@code quadrant} of {@code world}. */
    int players(RtpWorld world, Quadrant quadrant) {
        return world.world() == null ? 0 : (int) world.world().getPlayers().stream()
                .filter(player -> world.inQuadrant(player.getLocation(), quadrant))
                .count();
    }

    /** Remaining cooldown in milliseconds, or 0. */
    long cooldownLeft(Player player) {
        if (PermissionHelper.has(player, BYPASS_COOLDOWN)) {
            return 0;
        }
        Long until = cooldowns.get(player.getUniqueId());
        return until == null ? 0 : Math.max(0, until - System.currentTimeMillis());
    }

    // ---- charges ----------------------------------------------------------------------------

    /** Whether {@code /rtp} spends charges for this player at all. */
    boolean usesCharges(Player player) {
        return plugin.getConf().bool("rtp.charges.enabled", true) && !PermissionHelper.has(player, BYPASS_CHARGES);
    }

    /**
     * The highest {@code opencore.rtp.charges.max.<n>} the player holds, or
     * {@code rtp.charges.default-max} when they hold none.
     */
    int maxCharges(Player player) {
        int max = -1;
        for (PermissionAttachmentInfo info : player.getEffectivePermissions()) {
            String node = PermissionHelper.modern(info.getPermission());
            if (info.getValue() && node.startsWith(CHARGES_PREFIX)) {
                try {
                    max = Math.max(max, Integer.parseInt(node.substring(CHARGES_PREFIX.length())));
                } catch (NumberFormatException ignored) {
                    // Not a number; the node grants nothing.
                }
            }
        }
        return max >= 0 ? max : Math.max(0, plugin.getConf().integer("rtp.charges.default-max", 1));
    }

    /** {@code rtp.charges.refresh}: how long after the first spent charge every charge comes back. */
    private long refreshMillis() {
        long millis = Durations.tryParseMillis(plugin.getConf().string("rtp.charges.refresh", "10m"));
        return millis > 0L ? millis : 10L * 60_000L;
    }

    /** The player's current refresh window, or null when it has ended and they are back to full. */
    private Charges window(UUID id) {
        Charges spent = charges.get(id);
        if (spent != null && System.currentTimeMillis() >= spent.refreshAt()) {
            charges.remove(id, spent);
            return null;
        }
        return spent;
    }

    int chargesLeft(Player player) {
        Charges spent = window(player.getUniqueId());
        return Math.max(0, maxCharges(player) - (spent == null ? 0 : spent.used()));
    }

    /** Milliseconds until the player's charges refill to their max, or 0 when they are full. */
    long refreshLeft(Player player) {
        Charges spent = window(player.getUniqueId());
        return spent == null ? 0L : Math.max(0L, spent.refreshAt() - System.currentTimeMillis());
    }

    /** Spends one charge; the first charge spent from full starts the refresh window. */
    private void spendCharge(Player player) {
        long now = System.currentTimeMillis();
        charges.compute(player.getUniqueId(), (id, spent) -> spent == null || now >= spent.refreshAt()
                ? new Charges(1, now + refreshMillis())
                : new Charges(spent.used() + 1, spent.refreshAt()));
    }

    /** Charges spent in the current window, and when the window ends and they all come back. */
    private record Charges(int used, long refreshAt) {
    }

    /** The {@code /rtp} flow: cooldown and charges, search in the chosen quadrant, then a warmup teleport. */
    void randomTeleport(Player player, RtpWorld world, Quadrant quadrant) {
        if (!available(world)) {
            plugin.getMessages().send(player, "rtp.world-disabled");
            return;
        }
        long left = cooldownLeft(player);
        if (left > 0) {
            plugin.getMessages().send(player, "rtp.cooldown", "time", Durations.format(left));
            return;
        }
        if (usesCharges(player) && chargesLeft(player) <= 0) {
            plugin.getMessages().send(player, "rtp.no-charges", "max", maxCharges(player),
                    "time", Durations.format(refreshLeft(player)));
            return;
        }
        plugin.getMessages().send(player, "rtp.searching", "quadrant", quadrant.getId());
        find(world, quadrant).thenAccept(location -> TaskManager.runTask(player, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (location == null) {
                plugin.getMessages().send(player, "rtp.failed");
                return;
            }
            plugin.getTeleports().teleport(player, () -> location, success -> {
                if (success) {
                    cooldowns.put(player.getUniqueId(), System.currentTimeMillis()
                            + plugin.getConf().integer("rtp.cooldown-seconds", 30) * 1000L);
                    plugin.getMessages().send(player, "teleport.teleported-rtp");
                    if (usesCharges(player)) {
                        spendCharge(player);
                        plugin.getMessages().send(player, "rtp.charge-used", "charges", chargesLeft(player),
                                "max", maxCharges(player), "time", Durations.format(refreshLeft(player)));
                    }
                }
            });
        }));
    }

    /** An immediate RTP with no warmup or cooldown (zones, first join, respawn). */
    void randomTeleportNow(Player player, RtpWorld world, Consumer<Boolean> after) {
        if (!available(world)) {
            after.accept(false);
            return;
        }
        find(world).thenAccept(location -> TaskManager.runTask(player, () -> {
            if (location == null || !player.isOnline()) {
                after.accept(false);
                return;
            }
            Compat.teleportAsync(player, location).thenAccept(after::accept);
        }));
    }

    // ---- first join & respawn ----------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (player.hasPlayedBefore() || !plugin.getConf().bool("first-join-rtp.enabled", false) || !plugin.getConf().feature("rtp")) {
            return;
        }
        RtpWorld world = world(plugin.getConf().string("first-join-rtp.world", "overworld"));
        long delay = Math.max(1, plugin.getConf().integer("first-join-rtp.delay-ticks", 40));
        TaskManager.runTaskLater(player, () -> randomTeleportNow(player, world, success -> {
            if (!success && player.isOnline()) {
                plugin.getMessages().send(player, "rtp.first-join-failed");
            }
        }), delay);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (!plugin.getConf().bool("respawn-rtp.enabled", false) || !plugin.getConf().feature("rtp")
                || PermissionHelper.has(player, BYPASS_RESPAWN) || Integrations.inDungeonWorld(player.getLocation())) {
            // OpenDungeons sets where a runner respawns, and where anyone who died in a finished run returns to.
            return;
        }
        if (plugin.getConf().bool("respawn-rtp.respect-bed-spawn", true) && (event.isBedSpawn() || event.isAnchorSpawn())) {
            return;
        }
        List<String> blacklist = plugin.getConf().yaml().getStringList("respawn-rtp.world-blacklist");
        if (blacklist.contains(player.getWorld().getName())) {
            return;
        }
        RtpWorld world = world(plugin.getConf().string("respawn-rtp.world", "overworld"));
        if (!available(world)) {
            return;
        }
        Deque<Location> pool = respawnPool.get(world.key());
        Location ready = pool == null ? null : pool.pollFirst();
        if (ready != null) {
            event.setRespawnLocation(ready);
            return;
        }
        TaskManager.runTaskLater(player, () -> randomTeleportNow(player, world, success -> {
            if (!success && player.isOnline()) {
                plugin.getMessages().send(player, "rtp.respawn-failed");
            }
        }), 5L);
    }

    private void topUpRespawnPool() {
        if (!plugin.getConf().bool("respawn-rtp.enabled", false)) {
            return;
        }
        RtpWorld world = world(plugin.getConf().string("respawn-rtp.world", "overworld"));
        if (!available(world)) {
            return;
        }
        Deque<Location> pool = respawnPool.computeIfAbsent(world.key(), ignored -> new ConcurrentLinkedDeque<>());
        int target = Math.max(1, plugin.getConf().integer("respawn-rtp.pool-size", 8));
        if (pool.size() < target) {
            find(world).thenAccept(location -> {
                if (location != null) {
                    pool.addLast(location);
                }
            });
        }
    }
}
