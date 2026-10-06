package gg.drak.opendonut.rtp;

import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

/** One RTP destination from {@code donutrtpconfig.yml}. */
record RtpWorld(String key, boolean enabled, String worldName, boolean useWorldBorder, List<String> biomes,
                int minRadius, int maxRadius, int centerX, int centerZ, boolean circle, int minY, int maxY) {

    static RtpWorld from(String key, ConfigurationSection section) {
        return new RtpWorld(
                key,
                section.getBoolean("enabled", true),
                section.getString("world-name", key),
                section.getBoolean("use-world-border", false),
                section.getStringList("biomes").stream().map(b -> b.toLowerCase(Locale.ROOT)).toList(),
                Math.max(0, section.getInt("min-radius", 0)),
                Math.max(1, section.getInt("max-radius", 5000)),
                section.getInt("center-x", 0),
                section.getInt("center-z", 0),
                "circle".equalsIgnoreCase(section.getString("shape", "square")),
                section.getInt("min-y", -64),
                section.getInt("max-y", 320));
    }

    World world() {
        return Bukkit.getWorld(worldName);
    }

    /** The point the quadrants are split at: the world border's center when it is used. */
    int originX(World world) {
        return useWorldBorder ? world.getWorldBorder().getCenter().getBlockX() : centerX;
    }

    int originZ(World world) {
        return useWorldBorder ? world.getWorldBorder().getCenter().getBlockZ() : centerZ;
    }

    /** The search radius, kept 16 blocks inside the world border when it is used. */
    int outerRadius(World world) {
        return useWorldBorder ? (int) Math.max(1, world.getWorldBorder().getSize() / 2 - 16) : maxRadius;
    }

    /** Whether {@code location} lies in {@code quadrant} of this destination. */
    boolean inQuadrant(Location location, Quadrant quadrant) {
        World world = location.getWorld();
        return world != null && quadrant.contains(location.getX() - originX(world), location.getZ() - originZ(world));
    }

    /** The feature toggle that also governs this destination, for the three standard keys. */
    String featureKey() {
        return switch (key) {
            case "overworld" -> "rtp-overworld";
            case "nether" -> "rtp-nether";
            case "end" -> "rtp-end";
            default -> null;
        };
    }
}
