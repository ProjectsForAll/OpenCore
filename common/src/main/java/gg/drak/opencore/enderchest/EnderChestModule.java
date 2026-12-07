package gg.drak.opencore.enderchest;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.integration.Integrations;
import gg.drak.opencore.command.OcCommand;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.core.PlayerLifecycle;
import gg.drak.opencore.util.ItemCodec;
import gg.drak.opencore.util.Text;
import host.plas.bou.commands.CommandContext;
import host.plas.bou.scheduling.TaskManager;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * Double-size ender chests. With {@code features.enderchest-enabled} on, ender chests
 * (the block and {@code /ec}) open 54 slots: the first 27 are the player's vanilla ender
 * chest and stay in vanilla data, the other 27 are stored by OpenCore. Turning the
 * feature off returns everyone to vanilla chests with no loss; the extra rows wait in
 * the database.
 *
 * <p>Each chest is saved in full when its owner leaves, so staff with
 * {@code opencore.enderchest.edit} can view and edit it while they are offline; such
 * an edit is applied at the owner's next join.
 */
public final class EnderChestModule implements Module, PlayerLifecycle.PlayerData, Listener {
    private static final String EDIT_OTHERS = "opencore.commands.enderchest.edit";
    private static final int VANILLA = 27;
    private static final int SIZE = 54;

    private final OpenCore plugin = OpenCore.getInstance();
    private final Map<UUID, ItemStack[]> extra = new ConcurrentHashMap<>();
    private final Map<UUID, ItemStack[]> pendingFull = new ConcurrentHashMap<>();
    private String table;

    @Override
    public void enable() {
        table = plugin.getDatabase().table("enderchests");
        plugin.getDatabase().schema("CREATE TABLE IF NOT EXISTS " + table + " (uuid VARCHAR(36) NOT NULL PRIMARY KEY, "
                + "contents LONGTEXT NOT NULL, pending INT NOT NULL DEFAULT 0, updated BIGINT NOT NULL)");
        plugin.getLifecycle().register(this);
        plugin.registerListener(this);
        new EnderChestCommand();
    }

    // ---- lifecycle ---------------------------------------------------------------------

    @Override
    public void load(UUID uuid, String name) {
        plugin.getDatabase().queryOne("SELECT contents, pending FROM " + table + " WHERE uuid = ?", row -> {
            ItemStack[] full = ItemCodec.decode(row.getString(1), SIZE);
            ItemStack[] rows = new ItemStack[VANILLA];
            System.arraycopy(full, VANILLA, rows, 0, VANILLA);
            extra.put(uuid, rows);
            if (row.getInt(2) != 0) {
                pendingFull.put(uuid, full);
            }
            return null;
        }, uuid);
        extra.putIfAbsent(uuid, new ItemStack[VANILLA]);
    }

    @Override
    public void joined(Player player) {
        ItemStack[] full = pendingFull.remove(player.getUniqueId());
        if (full != null) {
            ItemStack[] vanilla = new ItemStack[VANILLA];
            System.arraycopy(full, 0, vanilla, 0, VANILLA);
            player.getEnderChest().setContents(vanilla);
            save(player);
        }
    }

    @Override
    public void unload(Player player) {
        save(player);
        extra.remove(player.getUniqueId());
    }

    private ItemStack[] full(Player player) {
        ItemStack[] out = new ItemStack[SIZE];
        ItemStack[] vanilla = player.getEnderChest().getContents();
        System.arraycopy(vanilla, 0, out, 0, Math.min(VANILLA, vanilla.length));
        ItemStack[] rows = extra.getOrDefault(player.getUniqueId(), new ItemStack[VANILLA]);
        System.arraycopy(rows, 0, out, VANILLA, VANILLA);
        return out;
    }

    private void save(Player player) {
        write(player.getUniqueId(), full(player), false);
    }

    private void write(UUID uuid, ItemStack[] contents, boolean pending) {
        String encoded = ItemCodec.encode(contents);
        long now = System.currentTimeMillis();
        plugin.getDatabase().run(() -> plugin.getDatabase().update(
                plugin.getDatabase().upsert(table, new String[]{"uuid"}, new String[]{"contents", "pending", "updated"}),
                uuid, encoded, pending, now));
    }

    // ---- the 54-slot view --------------------------------------------------------------

    private final class View implements InventoryHolder {
        private final UUID owner;
        private final String ownerName;
        private final boolean editable;
        @Getter
        private final Inventory inventory;

        View(UUID owner, String ownerName, boolean editable, ItemStack[] contents, boolean self) {
            this.owner = owner;
            this.ownerName = ownerName;
            this.editable = editable;
            String title = self ? plugin.getConf().string("enderchest.title", "Ender Chest")
                    : plugin.getConf().string("enderchest.title", "Ender Chest") + " - " + ownerName;
            this.inventory = Bukkit.createInventory(this, SIZE, Text.legacy(title));
            inventory.setContents(contents);
        }
    }

    /** Opens {@code owner}'s double chest for {@code viewer}. */
    void open(Player viewer, Player owner, boolean editable) {
        View view = new View(owner.getUniqueId(), owner.getName(), editable, full(owner), viewer.equals(owner));
        viewer.openInventory(view.getInventory());
        if (viewer.equals(owner)) {
            viewer.playSound(viewer.getLocation(), Sound.BLOCK_ENDER_CHEST_OPEN, 0.6F, 1F);
        }
    }

    private void close(View view) {
        ItemStack[] contents = view.getInventory().getContents();
        Player owner = Bukkit.getPlayer(view.owner);
        if (!view.editable) {
            return;
        }
        if (owner == null) {
            write(view.owner, contents, true);
            return;
        }
        ItemStack[] vanilla = new ItemStack[VANILLA];
        System.arraycopy(contents, 0, vanilla, 0, VANILLA);
        owner.getEnderChest().setContents(vanilla);
        ItemStack[] rows = new ItemStack[VANILLA];
        System.arraycopy(contents, VANILLA, rows, 0, VANILLA);
        extra.put(view.owner, rows);
        save(owner);
    }

    /**
     * Swaps the vanilla ender chest screen for the double one. Inventory wrappers are
     * recreated on every lookup, so the player's chest is matched with equals, not ==.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onOpenVanilla(InventoryOpenEvent event) {
        if (!plugin.getConf().feature("enderchest") || event.getInventory().getType() != InventoryType.ENDER_CHEST
                || !(event.getPlayer() instanceof Player player)
                || !event.getInventory().equals(player.getEnderChest()) || Integrations.inDungeonKit(player)) {
            // A kit run keeps the vanilla ender chest, which OpenDungeons gives back as it was
            // afterwards; the extra rows would let kit items out of the run.
            return;
        }
        event.setCancelled(true);
        TaskManager.runTask(player, () -> open(player, player, true));
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (event.getInventory().getHolder() instanceof View view && !view.editable) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof View view && !view.editable) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof View view) {
            close(view);
        }
    }

    /** Empties a player's stored extra rows (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        extra.put(uuid, new ItemStack[VANILLA]);
        plugin.getDatabase().run(() -> plugin.getDatabase().update("DELETE FROM " + table + " WHERE uuid = ?", uuid));
    }

    /** {@code /enderchest (player)} */
    private final class EnderChestCommand extends OcCommand {
        EnderChestCommand() {
            super("enderchest");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player viewer = player(ctx);
            if (viewer == null) {
                return;
            }
            boolean doubled = plugin.getConf().feature("enderchest");
            if (argCount(ctx) == 0 || arg(ctx, 0).equalsIgnoreCase(viewer.getName())) {
                if (doubled && !Integrations.inDungeonKit(viewer)) {
                    open(viewer, viewer, true);
                } else {
                    viewer.openInventory(viewer.getEnderChest());
                }
                return;
            }
            if (!permitted(ctx, "opencore.commands.enderchest.others") && !PermissionHelper.has(viewer, EDIT_OTHERS)) {
                return;
            }
            OfflinePlayer target = known(ctx, arg(ctx, 0)).orElse(null);
            if (target == null) {
                return;
            }
            boolean editable = PermissionHelper.has(viewer, EDIT_OTHERS);
            Player online = target.getPlayer();
            if (online != null) {
                if (doubled) {
                    open(viewer, online, editable);
                } else if (editable) {
                    viewer.openInventory(online.getEnderChest());
                } else {
                    View view = new View(online.getUniqueId(), online.getName(), false, full(online), false);
                    viewer.openInventory(view.getInventory());
                }
                return;
            }
            plugin.getDatabase().supply(() -> plugin.getDatabase().queryOne("SELECT contents FROM " + table + " WHERE uuid = ?",
                    row -> ItemCodec.decode(row.getString(1), SIZE), target.getUniqueId())).thenAccept(found ->
                    TaskManager.runTask(viewer, () -> {
                        if (found.isEmpty()) {
                            msg(viewer, "enderchest.no-data", "player", target.getName());
                            return;
                        }
                        View view = new View(target.getUniqueId(), target.getName(), editable, found.get(), false);
                        viewer.openInventory(view.getInventory());
                    }));
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 && PermissionHelper.has(ctx.getCommandSender(), EDIT_OTHERS) ? onlineNames(arg(ctx, 0)) : List.of();
        }
    }
}
