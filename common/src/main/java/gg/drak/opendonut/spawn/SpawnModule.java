package gg.drak.opendonut.spawn;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.config.YamlFile;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.selection.Cuboid;
import gg.drak.opendonut.util.StoredLocation;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import lombok.Getter;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

/**
 * Spawn points ({@code data/spawns.yml}), {@code /spawn}, {@code /setspawn}, first-join and respawn spawning,
 * plus the single main spawn ({@code /mainspawn}, {@code /setmainspawn}) that can receive every player on join.
 */
public final class SpawnModule implements Module, Listener {
    private final OpenDonut plugin = OpenDonut.getInstance();
    private final Map<String, Spawn> spawns = new ConcurrentHashMap<>();
    private YamlFile data;
    @Getter
    private StoredLocation mainSpawn;
    /** Whether every join, not only the first, lands at the main spawn. */
    @Getter
    private boolean mainSpawnOnJoin;

    @Override
    public void enable() {
        data = new YamlFile("data/spawns.yml", false);
        load();
        plugin.registerListener(this);
        new SpawnCommand();
        new SpawnsCommand();
        new SetSpawnCommand();
        new MainSpawnCommand();
        new SetMainSpawnCommand();
        new MainSpawnJoinCommand();
    }

    @Override
    public void reloadStoredData() {
        reload();
    }

    @Override
    public void reload() {
        data.reload();
        load();
    }

    private void load() {
        mainSpawn = StoredLocation.parse(data.getYaml().getString("main-spawn.location"));
        mainSpawnOnJoin = data.getYaml().getBoolean("main-spawn.every-join", false);
        spawns.clear();
        ConfigurationSection section = data.getYaml().getConfigurationSection("spawns");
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
        String path = "spawns." + spawn.getId();
        data.getYaml().set(path + ".location", spawn.getLocation().serialize());
        data.getYaml().set(path + ".region", spawn.getRegion() == null ? null : spawn.getRegion().serialize());
        data.getYaml().set(path + ".max-players", spawn.getMaxPlayers());
        data.save();
    }

    /** Spawns in id order (numeric ids sort numerically). */
    public List<Spawn> spawns() {
        List<Spawn> list = new ArrayList<>(spawns.values());
        list.sort(Comparator.comparing(Spawn::getId, SpawnModule::compareIds));
        return list;
    }

    public Spawn spawn(String id) {
        return id == null ? null : spawns.get(id);
    }

    /** The least crowded spawn relative to its capacity, or null when none exist. */
    public Spawn quietest() {
        return spawns.values().stream()
                .filter(spawn -> spawn.toLocation() != null)
                .min(Comparator.comparingDouble(spawn -> spawn.population() / (double) Math.max(1, spawn.getMaxPlayers())))
                .orElse(null);
    }

    /** The configured default spawn, else the quietest one. */
    public Spawn defaultSpawn() {
        Spawn configured = spawn(plugin.getConf().string("spawns.first-join-spawn-id", "1"));
        return configured != null && configured.toLocation() != null ? configured : quietest();
    }

    Spawn setLocation(String id, Location location) {
        Spawn spawn = spawns.computeIfAbsent(id, key -> new Spawn(key, StoredLocation.of(location), null, 100));
        spawn.setLocation(StoredLocation.of(location));
        save(spawn);
        return spawn;
    }

    void setRegion(Spawn spawn, Cuboid region) {
        spawn.setRegion(region);
        save(spawn);
    }

    void setMaxPlayers(Spawn spawn, int max) {
        spawn.setMaxPlayers(max);
        save(spawn);
    }

    void remove(Spawn spawn) {
        spawns.remove(spawn.getId());
        data.getYaml().set("spawns." + spawn.getId(), null);
        data.save();
    }

    void setMainSpawn(Location location) {
        mainSpawn = StoredLocation.of(location);
        data.getYaml().set("main-spawn.location", mainSpawn.serialize());
        data.save();
    }

    boolean toggleMainSpawnOnJoin() {
        mainSpawnOnJoin = !mainSpawnOnJoin;
        data.getYaml().set("main-spawn.every-join", mainSpawnOnJoin);
        data.save();
        return mainSpawnOnJoin;
    }

    /** The main spawn's live location, or null when it is unset or its world is not loaded. */
    public Location mainSpawnLocation() {
        return mainSpawn == null ? null : mainSpawn.toLocation();
    }

    public void teleportToMainSpawn(Player player) {
        plugin.getTeleports().teleport(player, this::mainSpawnLocation, "teleport.teleported-main-spawn");
    }

    public void teleport(Player player, Spawn spawn) {
        plugin.getTeleports().teleport(player, spawn::toLocation, "teleport.teleported-spawn", "id", spawn.getId());
    }

    /**
     * With the main spawn's every-join toggle on, every join lands there, first joins included;
     * otherwise only first joins are sent, to the default spawn, when that is enabled.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!plugin.getConf().feature("spawn")) {
            return;
        }
        Supplier<Location> destination;
        if (mainSpawnOnJoin && mainSpawn != null) {
            destination = this::mainSpawnLocation;
        } else if (!player.hasPlayedBefore() && plugin.getConf().bool("spawns.first-join-spawn-enabled", false)) {
            Spawn spawn = defaultSpawn();
            if (spawn == null) {
                return;
            }
            destination = spawn::toLocation;
        } else {
            return;
        }
        long delay = Math.max(1, plugin.getConf().integer("spawns.first-join-teleport-delay", 20));
        TaskManager.runTaskLater(player, () -> {
            Location location = destination.get();
            if (player.isOnline() && location != null) {
                player.teleportAsync(location);
            }
        }, delay);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onRespawn(PlayerRespawnEvent event) {
        if (!plugin.getConf().bool("spawns.respawn-to-spawn-enabled", false) || !plugin.getConf().feature("spawn")) {
            return;
        }
        if (plugin.getConf().bool("spawns.respect-bed-spawn", true) && (event.isBedSpawn() || event.isAnchorSpawn())) {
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
