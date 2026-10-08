package gg.drak.opendonut.selection;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;

/** An axis-aligned box of whole blocks in one world, inclusive on both corners. */
public record Cuboid(String world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {

    public static Cuboid of(Location a, Location b) {
        return new Cuboid(a.getWorld().getName(),
                Math.min(a.getBlockX(), b.getBlockX()), Math.min(a.getBlockY(), b.getBlockY()), Math.min(a.getBlockZ(), b.getBlockZ()),
                Math.max(a.getBlockX(), b.getBlockX()), Math.max(a.getBlockY(), b.getBlockY()), Math.max(a.getBlockZ(), b.getBlockZ()));
    }

    public boolean contains(Location location) {
        World w = location.getWorld();
        if (w == null || !w.getName().equals(world)) {
            return false;
        }
        int x = location.getBlockX();
        int y = location.getBlockY();
        int z = location.getBlockZ();
        return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
    }

    /** Whether {@code location} is above, inside or below the box, ignoring height. */
    public boolean containsColumn(Location location) {
        World w = location.getWorld();
        if (w == null || !w.getName().equals(world)) {
            return false;
        }
        int x = location.getBlockX();
        int z = location.getBlockZ();
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    /** The centre of the top face, or null when the world is not loaded. */
    public Location topCenter() {
        World w = Bukkit.getWorld(world);
        return w == null ? null : new Location(w, (minX + maxX + 1) / 2.0D, maxY + 1, (minZ + maxZ + 1) / 2.0D);
    }

    public String serialize() {
        return world + ";" + minX + ";" + minY + ";" + minZ + ";" + maxX + ";" + maxY + ";" + maxZ;
    }

    public static Cuboid parse(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String[] p = text.split(";");
        if (p.length != 7) {
            return null;
        }
        try {
            return new Cuboid(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]),
                    Integer.parseInt(p[4]), Integer.parseInt(p[5]), Integer.parseInt(p[6]));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    public String describe() {
        return world + " (" + minX + ", " + minY + ", " + minZ + ") → (" + maxX + ", " + maxY + ", " + maxZ + ")";
    }
}
