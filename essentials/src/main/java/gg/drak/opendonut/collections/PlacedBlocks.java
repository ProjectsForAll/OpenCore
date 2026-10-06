package gg.drak.opendonut.collections;

import gg.drak.opendonut.OpenDonut;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.bukkit.persistence.PersistentDataType;

/**
 * Which blocks a player placed, so breaking them again doesn't count toward collections.
 *
 * <p>Each chunk keeps its placed positions in its own persistent data, so the marks are
 * saved with the world and survive restarts. A chunk's set is cached while it's loaded,
 * and every change is written straight back to the chunk. Pistons carry marks along with
 * the blocks they push. Blocks that are gone without a player breaking them (explosions,
 * fire, fading, decay) lose their mark. A tree or giant mushroom growing over a spot
 * clears it, since those blocks are natural.
 */
final class PlacedBlocks implements Listener {
    private final NamespacedKey key = new NamespacedKey(OpenDonut.getInstance(), "placed_blocks");
    private final Map<String, Set<Integer>> cache = new ConcurrentHashMap<>();

    /** Whether a player placed {@code block}. */
    boolean isPlaced(Block block) {
        return positions(block.getChunk()).contains(pack(block));
    }

    /** Forgets {@code block}'s mark, returning whether it had one. */
    boolean clear(Block block) {
        Chunk chunk = block.getChunk();
        Set<Integer> set = positions(chunk);
        boolean removed = set.remove(pack(block));
        if (removed) {
            save(chunk, set);
        }
        return removed;
    }

    private void mark(Block block) {
        Chunk chunk = block.getChunk();
        Set<Integer> set = positions(chunk);
        if (set.add(pack(block))) {
            save(chunk, set);
        }
    }

    private Set<Integer> positions(Chunk chunk) {
        return cache.computeIfAbsent(id(chunk), ignored -> {
            Set<Integer> set = ConcurrentHashMap.newKeySet();
            int[] stored = chunk.getPersistentDataContainer().get(key, PersistentDataType.INTEGER_ARRAY);
            if (stored != null) {
                for (int position : stored) {
                    set.add(position);
                }
            }
            return set;
        });
    }

    private void save(Chunk chunk, Set<Integer> set) {
        if (set.isEmpty()) {
            chunk.getPersistentDataContainer().remove(key);
            return;
        }
        chunk.getPersistentDataContainer().set(key, PersistentDataType.INTEGER_ARRAY,
                set.stream().mapToInt(Integer::intValue).toArray());
    }

    private static String id(Chunk chunk) {
        return chunk.getWorld().getUID() + ":" + chunk.getX() + ":" + chunk.getZ();
    }

    /** x and z within the chunk (4 bits each) and y from the world's floor above them. */
    private static int pack(Block block) {
        int y = block.getY() - block.getWorld().getMinHeight();
        return (block.getX() & 15) | (block.getZ() & 15) << 4 | y << 8;
    }

    private void clearAll(List<Block> blocks) {
        for (Block block : blocks) {
            clear(block);
        }
    }

    private void move(List<Block> blocks, BlockFace direction) {
        Set<Block> moved = new HashSet<>();
        for (Block block : blocks) {
            if (clear(block)) {
                moved.add(block.getRelative(direction));
            }
        }
        moved.forEach(this::mark);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        mark(event.getBlockPlaced());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        move(event.getBlocks(), event.getDirection());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        move(event.getBlocks(), event.getDirection());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        clearAll(event.blockList());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        clearAll(event.blockList());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        clear(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFade(BlockFadeEvent event) {
        clear(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDecay(LeavesDecayEvent event) {
        clear(event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGrow(StructureGrowEvent event) {
        for (BlockState state : event.getBlocks()) {
            clear(state.getBlock());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onUnload(ChunkUnloadEvent event) {
        cache.remove(id(event.getChunk()));
    }
}
