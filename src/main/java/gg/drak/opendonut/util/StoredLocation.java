package gg.drak.opendonut.util;

import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

/**
 * A location stored by world name, so it survives the world being unloaded or the
 * server restarting, and resolves back to a {@link Location} only while the world is loaded.
 */
public record StoredLocation(String world, double x, double y, double z, float yaw, float pitch) {

    public static StoredLocation of(Location location) {
        World world = location.getWorld();
        return new StoredLocation(world == null ? "world" : world.getName(),
                location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch());
    }

    /** The live location, or null when the world is not loaded. */
    public Location toLocation() {
        World loaded = Bukkit.getWorld(world);
        return loaded == null ? null : new Location(loaded, x, y, z, yaw, pitch);
    }

    public boolean isWorldLoaded() {
        return Bukkit.getWorld(world) != null;
    }

    /** {@code world;x;y;z;yaw;pitch}, for YAML and single-column storage. */
    public String serialize() {
        return world + ";" + x + ";" + y + ";" + z + ";" + yaw + ";" + pitch;
    }

    public static StoredLocation parse(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String[] parts = text.split(";");
        if (parts.length < 4) {
            return null;
        }
        try {
            return new StoredLocation(parts[0],
                    Double.parseDouble(parts[1]), Double.parseDouble(parts[2]), Double.parseDouble(parts[3]),
                    parts.length > 4 ? Float.parseFloat(parts[4]) : 0F,
                    parts.length > 5 ? Float.parseFloat(parts[5]) : 0F);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    /** {@code world 12, 64, -30}, for showing to players. */
    public String describe() {
        return world + " " + (int) Math.floor(x) + ", " + (int) Math.floor(y) + ", " + (int) Math.floor(z);
    }

    public static String describe(Location location) {
        return of(location).describe();
    }

    /** A short dimension label ({@code overworld}, {@code nether}, {@code end}) for icons. */
    public static String dimension(World world) {
        if (world == null) {
            return "unknown";
        }
        return switch (world.getEnvironment()) {
            case NETHER -> "nether";
            case THE_END -> "end";
            case NORMAL -> "overworld";
            default -> world.getEnvironment().name().toLowerCase(Locale.ROOT);
        };
    }
}
