package gg.drak.opendonut.ffa;

import com.sk89q.worldedit.IncompleteRegionException;
import com.sk89q.worldedit.LocalSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldedit.regions.Region;
import com.sk89q.worldedit.regions.selector.CuboidRegionSelector;
import com.sk89q.worldedit.world.World;
import gg.drak.opendonut.selection.Cuboid;
import lombok.experimental.UtilityClass;
import org.bukkit.entity.Player;

/**
 * Reads and sets a player's WorldEdit selection. Only loaded after
 * {@code Integrations.worldEdit()} confirms WorldEdit is installed.
 */
@UtilityClass
class WorldEditSelections {
    /** The player's WorldEdit selection as a box, or null when there is no complete one. */
    static Cuboid get(Player player) {
        LocalSession session = WorldEdit.getInstance().getSessionManager().get(BukkitAdapter.adapt(player));
        World world = BukkitAdapter.adapt(player.getWorld());
        try {
            Region region = session.getSelection(world);
            BlockVector3 min = region.getMinimumPoint();
            BlockVector3 max = region.getMaximumPoint();
            return new Cuboid(player.getWorld().getName(), min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ());
        } catch (IncompleteRegionException exception) {
            return null;
        }
    }

    /** Makes {@code area} the player's WorldEdit cuboid selection; false when its world isn't loaded. */
    static boolean set(Player player, Cuboid area) {
        org.bukkit.World bukkitWorld = org.bukkit.Bukkit.getWorld(area.world());
        if (bukkitWorld == null) {
            return false;
        }
        com.sk89q.worldedit.entity.Player actor = BukkitAdapter.adapt(player);
        LocalSession session = WorldEdit.getInstance().getSessionManager().get(actor);
        World world = BukkitAdapter.adapt(bukkitWorld);
        CuboidRegionSelector selector = new CuboidRegionSelector(world,
                BlockVector3.at(area.minX(), area.minY(), area.minZ()), BlockVector3.at(area.maxX(), area.maxY(), area.maxZ()));
        session.setRegionSelector(world, selector);
        session.dispatchCUISelection(actor);
        return true;
    }
}
