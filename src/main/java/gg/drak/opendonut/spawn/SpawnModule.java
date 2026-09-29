package gg.drak.opendonut.spawn;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.config.YamlFile;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.selection.Cuboid;
import gg.drak.opendonut.selection.SelectionWand;
import gg.drak.opendonut.util.StoredLocation;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

/** Spawn points ({@code data/spawns.yml}), {@code /spawn}, {@code /setspawn}, first-join and respawn spawning. */
public final class SpawnModule implements Module, Listener {
    private final DonutSMPCore plugin;
    private final SelectionWand wand;
    private final Map<String, Spawn> spawns = new ConcurrentHashMap<>();
    private YamlFile data;

    public SpawnModule(DonutSMPCore plugin, SelectionWand wand) {
        this.plugin = plugin;
        this.wand = wand;
    }

    @Override
    public void enable() {
        data = new YamlFile(plugin, "data/spawns.yml", false);
        load();
        plugin.registerListener(this);
        new SpawnCommand(plugin, this);
        new SetSpawnCommand(plugin, this, wand);
    }

    @Override
    public void reload() {
        data.reload();
        load();
    }

    private void load() {
        spawns.clear();
        ConfigurationSection section = data.yaml().getConfigurationSection("spawns");
        if (section == null) {
            return;
        }
        for (String id : section.getKeys(false)) {
            StoredLocation location = StoredLocation.parse(section.getString(id + ".location"));
            if (location == null) {
                continue;
            }
            spawns.put(id, new Spawn(id, location, Cuboid.parse(section.getString(id + ".region")),
                    section.getInt(id + ".max-players", 100)));
        }
    }

    private void save(Spawn spawn) {
        String path = "spawns." + spawn.id();
        data.yaml().set(path + ".location", spawn.location().serialize());
        data.yaml().set(path + ".region", spawn.region() == null ? null : spawn.region().serialize());
        data.yaml().set(path + ".max-players", spawn.maxPlayers());
        data.save();
    }

    /** Spawns in id order (numeric ids sort numerically). */
    public List<Spawn> spawns() {
        List<Spawn> list = new ArrayList<>(spawns.values());
        list.sort(Comparator.comparing(Spawn::id, SpawnModule::compareIds));
        return list;
    }

    public Spawn spawn(String id) {
        return id == null ? null : spawns.get(id);
    }

    /** The least crowded spawn relative to its capacity, or null when none exist. */
    public Spawn quietest() {
        return spawns.values().stream()
                .filter(spawn -> spawn.toLocation() != null)
                .min(Comparator.comparingDouble(spawn -> spawn.population() / (double) Math.max(1, spawn.maxPlayers())))
                .orElse(null);
    }

    /** The configured default spawn, else the quietest one. */
    public Spawn defaultSpawn() {
        Spawn configured = spawn(plugin.conf().string("spawns.first-join-spawn-id", "1"));
        return configured != null && configured.toLocation() != null ? configured : quietest();
    }

    Spawn setLocation(String id, Location location) {
        Spawn spawn = spawns.computeIfAbsent(id, key -> new Spawn(key, StoredLocation.of(location), null, 100));
        spawn.location(StoredLocation.of(location));
        save(spawn);
        return spawn;
    }

    void setRegion(Spawn spawn, Cuboid region) {
        spawn.region(region);
        save(spawn);
    }

    void setMaxPlayers(Spawn spawn, int max) {
        spawn.maxPlayers(max);
        save(spawn);
    }

    void remove(Spawn spawn) {
        spawns.remove(spawn.id());
        data.yaml().set("spawns." + spawn.id(), null);
        data.save();
    }

    public void teleport(Player player, Spawn spawn) {
        plugin.teleports().teleport(player, spawn::toLocation, "teleport.teleported-spawn", "id", spawn.id());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (player.hasPlayedBefore() || !plugin.conf().bool("spawns.first-join-spawn-enabled", false)
                || !plugin.conf().feature("spawn")) {
            return;
        }
        Spawn spawn = defaultSpawn();
        if (spawn == null) {
            return;
        }
        long delay = Math.max(1, plugin.conf().integer("spawns.first-join-teleport-delay", 20));
        TaskManager.runTaskLater(player, () -> {
            Location location = spawn.toLocation();
            if (player.isOnline() && location != null) {
                player.teleportAsync(location);
            }
        }, delay);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent event) {
        if (!plugin.conf().bool("spawns.respawn-to-spawn-enabled", false) || !plugin.conf().feature("spawn")) {
            return;
        }
        if (plugin.conf().bool("spawns.respect-bed-spawn", true) && (event.isBedSpawn() || event.isAnchorSpawn())) {
            return;
        }
        Spawn spawn = defaultSpawn();
        Location location = spawn == null ? null : spawn.toLocation();
        if (location != null) {
            event.setRespawnLocation(location);
        }
    }

    private static int compareIds(String a, String b) {
        try {
            return Integer.compare(Integer.parseInt(a), Integer.parseInt(b));
        } catch (NumberFormatException exception) {
            return a.compareToIgnoreCase(b);
        }
    }
}
