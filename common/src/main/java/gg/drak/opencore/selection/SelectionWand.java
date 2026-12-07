package gg.drak.opencore.selection;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.util.Keys;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.util.Compat;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.gui.Items;
import host.plas.bou.commands.CommandContext;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * The admin selection wand: left-click a block for corner one, right-click for corner
 * two. Spawn areas, RTP zones and FFA regions are defined from the resulting box.
 */
public final class SelectionWand implements Module, Listener {
    private final OpenCore plugin = OpenCore.getInstance();
    private final Map<UUID, Location[]> corners = new ConcurrentHashMap<>();
    private NamespacedKey key;

    @Override
    public void enable() {
        key = Keys.of("selection_wand");
        plugin.registerListener(this);
        new WandCommand();
    }

    public ItemStack wand() {
        ItemStack item = Items.of(Material.BLAZE_ROD).name(Lang.text("menus.selection-wand.name"))
                .lore(Lang.lines("menus.selection-wand.lore")).glow().build();
        Compat.editMeta(item, meta -> meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1));
        return item;
    }

    public boolean isWand(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE);
    }

    /** The player's selected box, or null when a corner is missing or they differ in world. */
    public Cuboid selection(Player player) {
        Location[] pair = corners.get(player.getUniqueId());
        if (pair == null || pair[0] == null || pair[1] == null || pair[0].getWorld() != pair[1].getWorld()) {
            return null;
        }
        return Cuboid.of(pair[0], pair[1]);
    }

    /** Sets corner one ({@code index} 0) or two ({@code index} 1) of the player's selection. */
    public void corner(Player player, int index, Location location) {
        corners.computeIfAbsent(player.getUniqueId(), ignored -> new Location[2])[index] = Compat.blockLocation(location);
    }

    /** Sets both corners to the opposite corners of {@code area}; false when its world isn't loaded. */
    public boolean select(Player player, Cuboid area) {
        org.bukkit.World world = org.bukkit.Bukkit.getWorld(area.world());
        if (world == null) {
            return false;
        }
        corners.put(player.getUniqueId(), new Location[]{
                new Location(world, area.minX(), area.minY(), area.minZ()),
                new Location(world, area.maxX(), area.maxY(), area.maxZ())});
        return true;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getClickedBlock() == null || !isWand(event.getItem())) {
            return;
        }
        Player player = event.getPlayer();
        if (!PermissionHelper.has(player, "opencore.commands.donutcorewand.default")
                && !PermissionHelper.has(player, "opencore.commands.ffa.admin")) {
            return;
        }
        int index;
        if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
            index = 0;
        } else if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            index = 1;
        } else {
            return;
        }
        event.setCancelled(true);
        Location location = event.getClickedBlock().getLocation();
        corners.computeIfAbsent(player.getUniqueId(), ignored -> new Location[2])[index] = location;
        plugin.getMessages().send(player, index == 0 ? "selection.pos1" : "selection.pos2",
                "coords", location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        corners.remove(event.getPlayer().getUniqueId());
    }

    /** {@code /donutcorewand} */
    private static final class WandCommand extends OcCommand {
        private final SelectionWand wand = OpenCore.getInstance().getWand();

        WandCommand() {
            super("donutcorewand");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player player = player(ctx);
            if (player != null) {
                player.getInventory().addItem(wand.wand());
                msg(player, "selection.wand-given");
            }
        }
    }
}
