package gg.drak.opencore.rtp;

import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.PlayerLifecycle;
import gg.drak.opencore.database.Database;
import gg.drak.opencore.integration.Integrations;
import gg.drak.opencore.util.StoredLocation;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;

/**
 * Where each player last was in every RTP destination's world, for the menu's
 * "Return to Last Location?" button. A spot is recorded when the player leaves the world by
 * teleport or portal, dies in it, or logs out in it. Online players are cached.
 */
final class LastLocations implements PlayerLifecycle.PlayerData, Listener {
    private final OpenCore plugin = OpenCore.getInstance();
    private final Database database = plugin.getDatabase();
    private final String table = database.table("rtp_last_locations");
    private final RtpModule rtp;
    private final Map<UUID, Map<String, StoredLocation>> cache = new ConcurrentHashMap<>();

    LastLocations(RtpModule rtp) {
        this.rtp = rtp;
    }

    void enable() {
        database.schema("CREATE TABLE IF NOT EXISTS " + table + " (uuid VARCHAR(36) NOT NULL, world VARCHAR(128) NOT NULL, "
                + "location VARCHAR(255) NOT NULL, updated BIGINT NOT NULL, PRIMARY KEY (uuid, world))");
        plugin.getLifecycle().register(this);
        plugin.registerListener(this);
    }

    /**
     * Where an online player last was in {@code world}, or null if they have not been there.
     * Without a recorded spot, the newest {@code /back} entry in that world is used.
     */
    StoredLocation get(Player player, String world) {
        StoredLocation recorded = cache.getOrDefault(player.getUniqueId(), Map.of()).get(world);
        if (recorded != null) {
            return recorded;
        }
        return plugin.getLocations().history(player.getUniqueId()).stream()
                .filter(location -> location.world().equals(world))
                .findFirst().orElse(null);
    }

    void wipe(UUID uuid) {
        cache.computeIfPresent(uuid, (id, locations) -> new ConcurrentHashMap<>());
        database.run(() -> database.update("DELETE FROM " + table + " WHERE uuid = ?", uuid));
    }

    @Override
    public void load(UUID uuid, String name) {
        Map<String, StoredLocation> locations = new ConcurrentHashMap<>();
        for (String text : database.query("SELECT location FROM " + table + " WHERE uuid = ?", row -> row.getString(1), uuid)) {
            StoredLocation location = StoredLocation.parse(text);
            if (location != null) {
                locations.put(location.world(), location);
            }
        }
        cache.put(uuid, locations);
    }

    @Override
    public void unload(Player player) {
        record(player, player.getLocation());
        cache.remove(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        recordLeaving(event);
    }

    /** Portal events have their own handler list, so the teleport handler does not receive them. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPortal(PlayerPortalEvent event) {
        recordLeaving(event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        record(event.getEntity(), event.getEntity().getLocation());
    }

    private void recordLeaving(PlayerTeleportEvent event) {
        Location to = event.getTo();
        if (to != null && to.getWorld() != event.getFrom().getWorld()) {
            record(event.getPlayer(), event.getFrom());
        }
    }

    private void record(Player player, Location location) {
        // A spot in the void is nowhere to return to; the one recorded before it stays.
        if (location.getWorld() == null || location.getY() < location.getWorld().getMinHeight()
                || !rtp.isDestination(location.getWorld().getName()) || Integrations.inDungeonWorld(location)) {
            return;
        }
        UUID uuid = player.getUniqueId();
        StoredLocation stored = StoredLocation.of(location);
        cache.computeIfAbsent(uuid, ignored -> new ConcurrentHashMap<>()).put(stored.world(), stored);
        long now = System.currentTimeMillis();
        database.run(() -> database.update(
                database.upsert(table, new String[]{"uuid", "world"}, new String[]{"location", "updated"}),
                uuid, stored.world(), stored.serialize(), now));
    }
}
