package gg.drak.opendonut.spawn;

import gg.drak.opendonut.selection.Cuboid;
import gg.drak.opendonut.util.StoredLocation;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * A spawn point. With a region set, players standing in it count towards the spawn's
 * population and see it marked as where they are.
 */
public final class Spawn {
    private final String id;
    private StoredLocation location;
    private Cuboid region;
    private int maxPlayers;

    Spawn(String id, StoredLocation location, Cuboid region, int maxPlayers) {
        this.id = id;
        this.location = location;
        this.region = region;
        this.maxPlayers = maxPlayers;
    }

    public String id() {
        return id;
    }

    public StoredLocation location() {
        return location;
    }

    void location(StoredLocation location) {
        this.location = location;
    }

    public Cuboid region() {
        return region;
    }

    void region(Cuboid region) {
        this.region = region;
    }

    public int maxPlayers() {
        return maxPlayers;
    }

    void maxPlayers(int maxPlayers) {
        this.maxPlayers = maxPlayers;
    }

    public boolean contains(Player player) {
        return region != null && region.contains(player.getLocation());
    }

    /** Players in the region, or in the spawn's world when no region is set. */
    public int population() {
        int count = 0;
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (region != null ? region.contains(player.getLocation())
                    : player.getWorld().getName().equals(location.world())) {
                count++;
            }
        }
        return count;
    }

    public Location toLocation() {
        return location == null ? null : location.toLocation();
    }
}
