package gg.drak.opendonut.selection;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.gui.Items;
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
 * two. Spawn areas and RTP zones are defined from the resulting box.
 */
public final class SelectionWand implements Module, Listener {
    private final DonutSMPCore plugin;
    private final Map<UUID, Location[]> corners = new ConcurrentHashMap<>();
    private NamespacedKey key;

    public SelectionWand(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        key = new NamespacedKey(plugin, "selection_wand");
        plugin.registerListener(this);
        new WandCommand(plugin, this);
    }

    public ItemStack wand() {
        ItemStack item = Items.of(Material.BLAZE_ROD).name("#FFD700ѕᴇʟᴇᴄᴛɪᴏɴ ᴡᴀɴᴅ")
                .lore("#AAAAAALeft-click: corner 1", "#AAAAAARight-click: corner 2").glow().build();
        item.editMeta(meta -> meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1));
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

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getClickedBlock() == null || !isWand(event.getItem())) {
            return;
        }
        Player player = event.getPlayer();
        if (!player.hasPermission("donutcore.admin")) {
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
        plugin.messages().send(player, index == 0 ? "selection.pos1" : "selection.pos2",
                "coords", location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        corners.remove(event.getPlayer().getUniqueId());
    }

    /** {@code /donutcorewand} */
    private static final class WandCommand extends OdCommand {
        private final SelectionWand wand;

        WandCommand(DonutSMPCore plugin, SelectionWand wand) {
            super(plugin, "donutcorewand");
            this.wand = wand;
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
