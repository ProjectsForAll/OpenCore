package gg.drak.opendonut.rtp;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.selection.SelectionWand;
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

/**
 * Random teleport: {@code /rtp}, first-join RTP, respawn RTP and RTP zones. Destinations
 * come from {@code donutrtpconfig.yml}; each can be switched off there, and the three
 * standard ones also by their {@code features.rtp-<world>-enabled} toggle.
 */
public final class RtpModule implements Module, Listener {
    public static final String BYPASS_COOLDOWN = "donutsmpcore.rtp.bypass-cooldown";
    public static final String BYPASS_RESPAWN = "donutsmpcore.respawnrtp.bypass";

    private final DonutSMPCore plugin;
    private final SelectionWand wand;
    private final Map<String, RtpWorld> worlds = new LinkedHashMap<>();
    private final Map<UUID, Long> cooldowns = new ConcurrentHashMap<>();
    /** Pre-found safe spots for respawn RTP, so a respawn can land instantly. */
    private final Map<String, Deque<Location>> respawnPool = new ConcurrentHashMap<>();
    private RtpZones zones;

    public RtpModule(DonutSMPCore plugin, SelectionWand wand) {
        this.plugin = plugin;
        this.wand = wand;
    }

    @Override
    public void enable() {
        loadWorlds();
        plugin.registerListener(this);
        new RtpCommand(plugin, this);
        zones = new RtpZones(plugin, this, wand);
        zones.enable();
        TaskManager.runTaskTimer(this::topUpRespawnPool, 200L, 200L);
    }

    @Override
    public void disable() {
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
        var config = plugin.files().get("donutrtpconfig.yml");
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

    /** Whether players may RTP to {@code world} right now. */
    boolean available(RtpWorld world) {
        if (world == null || !world.enabled() || world.world() == null) {
            return false;
        }
        String feature = world.featureKey();
        return feature == null || plugin.conf().feature(feature);
    }

    CompletableFuture<Location> find(RtpWorld world) {
        return SafeLocationFinder.find(world, Math.max(1, plugin.conf().integer("rtp.max-attempts", 25)));
    }

    /** Remaining cooldown in milliseconds, or 0. */
    long cooldownLeft(Player player) {
        if (player.hasPermission(BYPASS_COOLDOWN)) {
            return 0;
        }
        Long until = cooldowns.get(player.getUniqueId());
        return until == null ? 0 : Math.max(0, until - System.currentTimeMillis());
    }

    /** The {@code /rtp} flow: cooldown, search, then a warmup teleport. */
    void randomTeleport(Player player, RtpWorld world) {
        if (!available(world)) {
            plugin.messages().send(player, "rtp.world-disabled");
            return;
        }
        long left = cooldownLeft(player);
        if (left > 0) {
            plugin.messages().send(player, "rtp.cooldown", "time", gg.drak.opendonut.util.Durations.format(left));
            return;
        }
        plugin.messages().send(player, "rtp.searching");
        find(world).thenAccept(location -> TaskManager.runTask(player, () -> {
            if (!player.isOnline()) {
                return;
            }
            if (location == null) {
                plugin.messages().send(player, "rtp.failed");
                return;
            }
            plugin.teleports().teleport(player, () -> location, success -> {
                if (success) {
                    cooldowns.put(player.getUniqueId(), System.currentTimeMillis()
                            + plugin.conf().integer("rtp.cooldown-seconds", 30) * 1000L);
                    plugin.messages().send(player, "teleport.teleported-rtp");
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
            player.teleportAsync(location).thenAccept(after::accept);
        }));
    }

    // ---- first join & respawn ----------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (player.hasPlayedBefore() || !plugin.conf().bool("first-join-rtp.enabled", false) || !plugin.conf().feature("rtp")) {
            return;
        }
        RtpWorld world = world(plugin.conf().string("first-join-rtp.world", "overworld"));
        long delay = Math.max(1, plugin.conf().integer("first-join-rtp.delay-ticks", 40));
        TaskManager.runTaskLater(player, () -> randomTeleportNow(player, world, success -> {
            if (!success && player.isOnline()) {
                plugin.messages().send(player, "rtp.first-join-failed");
            }
        }), delay);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (!plugin.conf().bool("respawn-rtp.enabled", false) || !plugin.conf().feature("rtp")
                || player.hasPermission(BYPASS_RESPAWN)) {
            return;
        }
        if (plugin.conf().bool("respawn-rtp.respect-bed-spawn", true) && (event.isBedSpawn() || event.isAnchorSpawn())) {
            return;
        }
        List<String> blacklist = plugin.conf().yaml().getStringList("respawn-rtp.world-blacklist");
        if (blacklist.contains(player.getWorld().getName())) {
            return;
        }
        RtpWorld world = world(plugin.conf().string("respawn-rtp.world", "overworld"));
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
                plugin.messages().send(player, "rtp.respawn-failed");
            }
        }), 5L);
    }

    private void topUpRespawnPool() {
        if (!plugin.conf().bool("respawn-rtp.enabled", false)) {
            return;
        }
        RtpWorld world = world(plugin.conf().string("respawn-rtp.world", "overworld"));
        if (!available(world)) {
            return;
        }
        Deque<Location> pool = respawnPool.computeIfAbsent(world.key(), ignored -> new ConcurrentLinkedDeque<>());
        int target = Math.max(1, plugin.conf().integer("respawn-rtp.pool-size", 8));
        if (pool.size() < target) {
            find(world).thenAccept(location -> {
                if (location != null) {
                    pool.addLast(location);
                }
            });
        }
    }
}
