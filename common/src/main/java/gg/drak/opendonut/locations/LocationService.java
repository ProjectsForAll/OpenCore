package gg.drak.opendonut.locations;

import gg.drak.opendonut.integration.Integrations;
import gg.drak.opendonut.util.Compat;
import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.core.PlayerLifecycle;
import gg.drak.opendonut.util.StoredLocation;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

/**
 * Where players have been: the {@code /back} history, the last death, the last logout,
 * and a teleport staff queued for an offline player to be applied at their next join.
 *
 * <p>Online players are cached; offline lookups read the database and must run off the
 * main thread (through {@link gg.drak.opendonut.database.Database#supply}).
 */
public final class LocationService implements Module, PlayerLifecycle.PlayerData, Listener {
    private static final String LOGOUT = "LOGOUT";
    private static final String DEATH = "DEATH";
    private static final String PENDING = "PENDING";

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final Map<UUID, List<StoredLocation>> history = new ConcurrentHashMap<>();
    private final Map<UUID, StoredLocation> deaths = new ConcurrentHashMap<>();
    private final Map<UUID, StoredLocation> pending = new ConcurrentHashMap<>();
    private final Set<UUID> ignoreNextTeleport = ConcurrentHashMap.newKeySet();
    private String locationTable;
    private String historyTable;

    @Override
    public void enable() {
        locationTable = plugin.getDatabase().table("player_locations");
        historyTable = plugin.getDatabase().table("back_history");
        plugin.getDatabase().schema(
                "CREATE TABLE IF NOT EXISTS " + locationTable + " (uuid VARCHAR(36) NOT NULL, kind VARCHAR(16) NOT NULL, "
                        + "location VARCHAR(255) NOT NULL, updated BIGINT NOT NULL, PRIMARY KEY (uuid, kind))",
                "CREATE TABLE IF NOT EXISTS " + historyTable + " (uuid VARCHAR(36) NOT NULL, position INT NOT NULL, "
                        + "location VARCHAR(255) NOT NULL, PRIMARY KEY (uuid, position))");
        plugin.getLifecycle().register(this);
        plugin.registerListener(this);
    }

    public int historySize() {
        return Math.max(1, plugin.getConf().integer("back.history-size", 5));
    }

    // ---- lifecycle ---------------------------------------------------------------------

    @Override
    public void load(UUID uuid, String name) {
        history.put(uuid, readHistory(uuid));
        readKind(uuid, DEATH).ifPresentOrElse(location -> deaths.put(uuid, location), () -> deaths.remove(uuid));
        readKind(uuid, PENDING).ifPresentOrElse(location -> pending.put(uuid, location), () -> pending.remove(uuid));
    }

    @Override
    public void joined(Player player) {
        StoredLocation queued = pending.remove(player.getUniqueId());
        if (queued == null) {
            return;
        }
        UUID uuid = player.getUniqueId();
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                "DELETE FROM " + locationTable + " WHERE uuid = ? AND kind = ?", uuid, PENDING));
        Location target = queued.toLocation();
        if (target != null) {
            pushHistory(player, player.getLocation());
            ignoreNextTeleport.add(uuid);
            Compat.teleportAsync(player, target);
        }
    }

    @Override
    public void unload(Player player) {
        UUID uuid = player.getUniqueId();
        writeKind(uuid, LOGOUT, StoredLocation.of(player.getLocation()));
        history.remove(uuid);
        deaths.remove(uuid);
        pending.remove(uuid);
        ignoreNextTeleport.remove(uuid);
    }

    // ---- events ------------------------------------------------------------------------

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (Integrations.inDuels(player)) {
            // Dying in an OpenDuels arena is not a survival death to go /back to.
            return;
        }
        StoredLocation location = StoredLocation.of(player.getLocation());
        deaths.put(player.getUniqueId(), location);
        writeKind(player.getUniqueId(), DEATH, location);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        if (ignoreNextTeleport.remove(player.getUniqueId())) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getWorld() == to.getWorld() && from.distanceSquared(to) < 4.0D) {
            return;
        }
        // OpenDuels returns players from the arena after marking them free again, so the
        // arena itself is checked as well as their state; /back never leads into an arena.
        if (Integrations.inDuels(player) || Integrations.inDuelArena(from)) {
            return;
        }
        pushHistory(player, from);
    }

    // ---- back history ------------------------------------------------------------------

    /** Newest first. For an offline player this reads the database; call it off the main thread. */
    public List<StoredLocation> history(UUID uuid) {
        List<StoredLocation> cached = history.get(uuid);
        return cached != null ? List.copyOf(cached) : readHistory(uuid);
    }

    public void pushHistory(Player player, Location location) {
        List<StoredLocation> entries = history.computeIfAbsent(player.getUniqueId(), ignored -> new ArrayList<>());
        StoredLocation stored = StoredLocation.of(location);
        synchronized (entries) {
            if (!entries.isEmpty() && sameBlock(entries.get(0), stored)) {
                return;
            }
            entries.add(0, stored);
            while (entries.size() > historySize()) {
                entries.remove(entries.size() - 1);
            }
        }
        writeHistory(player.getUniqueId(), List.copyOf(entries));
    }

    /** Skips recording the player's next teleport (used for /back itself and staff moves). */
    public void ignoreNextTeleport(UUID uuid) {
        ignoreNextTeleport.add(uuid);
    }

    // ---- death, logout, pending --------------------------------------------------------

    /** For an offline player this reads the database; call it off the main thread. */
    public StoredLocation death(UUID uuid) {
        StoredLocation cached = deaths.get(uuid);
        return cached != null ? cached : readKind(uuid, DEATH).orElse(null);
    }

    public void clearDeath(UUID uuid) {
        deaths.remove(uuid);
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                "DELETE FROM " + locationTable + " WHERE uuid = ? AND kind = ?", uuid, DEATH));
    }

    /**
     * Where an offline player is: their queued staff teleport if any, else where they
     * logged out. Reads the database; call it off the main thread.
     */
    public StoredLocation offlineLocation(UUID uuid) {
        return readKind(uuid, PENDING).or(() -> readKind(uuid, LOGOUT)).orElse(null);
    }

    /** Queues a teleport for an offline player, applied when they next join. */
    public void queueTeleport(UUID uuid, Location location) {
        StoredLocation stored = StoredLocation.of(location);
        writeKind(uuid, PENDING, stored);
    }

    // ---- storage -----------------------------------------------------------------------

    private List<StoredLocation> readHistory(UUID uuid) {
        List<StoredLocation> rows = plugin.getDatabase().query(
                "SELECT location FROM " + historyTable + " WHERE uuid = ? ORDER BY position",
                row -> StoredLocation.parse(row.getString(1)), uuid);
        List<StoredLocation> out = new ArrayList<>();
        for (StoredLocation location : rows) {
            if (location != null && out.size() < historySize()) {
                out.add(location);
            }
        }
        return out;
    }

    private void writeHistory(UUID uuid, List<StoredLocation> entries) {
        plugin.getDatabase().run(() -> {
            plugin.getDatabase().update("DELETE FROM " + historyTable + " WHERE uuid = ?", uuid);
            for (int i = 0; i < entries.size(); i++) {
                plugin.getDatabase().update("INSERT INTO " + historyTable + " (uuid, position, location) VALUES (?, ?, ?)",
                        uuid, i, entries.get(i).serialize());
            }
        });
    }

    private java.util.Optional<StoredLocation> readKind(UUID uuid, String kind) {
        return plugin.getDatabase().queryOne("SELECT location FROM " + locationTable + " WHERE uuid = ? AND kind = ?",
                row -> StoredLocation.parse(row.getString(1)), uuid, kind);
    }

    private void writeKind(UUID uuid, String kind, StoredLocation location) {
        long now = System.currentTimeMillis();
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                plugin.getDatabase().upsert(locationTable, new String[]{"uuid", "kind"}, new String[]{"location", "updated"}),
                uuid, kind, location.serialize(), now));
    }

    private static boolean sameBlock(StoredLocation a, StoredLocation b) {
        return a.world().equals(b.world())
                && (int) Math.floor(a.x()) == (int) Math.floor(b.x())
                && (int) Math.floor(a.y()) == (int) Math.floor(b.y())
                && (int) Math.floor(a.z()) == (int) Math.floor(b.z());
    }

    /** Removes everything stored for a player (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        history.remove(uuid);
        deaths.remove(uuid);
        plugin.getDatabase().run(() -> {
            plugin.getDatabase().update("DELETE FROM " + historyTable + " WHERE uuid = ?", uuid);
            plugin.getDatabase().update("DELETE FROM " + locationTable + " WHERE uuid = ? AND kind <> ?", uuid, LOGOUT);
        });
    }
}
