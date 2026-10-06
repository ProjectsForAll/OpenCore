package gg.drak.opendonut.spawn;

import gg.drak.opendonut.selection.Cuboid;
import gg.drak.opendonut.util.StoredLocation;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * A spawn point. With a region set, players standing in it count towards the spawn's
 * population and see it marked as where they are.
 */
@AllArgsConstructor(access = AccessLevel.PACKAGE)
public final class Spawn {
    @Getter
    private final String id;
    @Getter @Setter(AccessLevel.PACKAGE)
    private StoredLocation location;
    @Getter @Setter(AccessLevel.PACKAGE)
    private Cuboid region;
    @Getter @Setter(AccessLevel.PACKAGE)
    private int maxPlayers;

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
