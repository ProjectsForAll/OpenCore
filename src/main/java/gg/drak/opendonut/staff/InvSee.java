package gg.drak.opendonut.staff;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.util.StoredLocation;
import gg.drak.opendonut.util.Text;
import host.plas.bou.commands.CommandContext;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/**
 * {@code /invsee <player>}. Online players are shown live in both directions; offline
 * players show their inventory from when they left, and edits apply at their next join.
 * Editing needs {@code donutsmpcore.staff.invsee.edit} and is refused for targets with
 * {@code donutsmpcore.staff.invsee.preventmodify}.
 *
 * <p>Layout: rows 1-3 storage, row 4 hotbar, then armour (boots to helmet) and off hand.
 */
final class InvSee implements Listener {
    private static final String EDIT = "donutsmpcore.staff.invsee.edit";
    private static final String PREVENT = "donutsmpcore.staff.invsee.preventmodify";
    private static final String LOCATION = "donutsmpcore.staff.invsee.location";
    private static final int EDITABLE = 41;
    private static final int INFO_SLOT = 49;
    private static final int LOCATION_SLOT = 53;

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final InventoryStore store = OpenDonut.getInstance().getInventories();

    /** Maps a view slot to the player-inventory layout used by {@link InventoryStore}. */
    private static int toStore(int view) {
        if (view < 27) {
            return view + 9;
        }
        if (view < 36) {
            return view - 27;
        }
        return view;
    }

    final class Session implements InventoryHolder {
        private final Player viewer;
        private final UUID target;
        private final String name;
        private final boolean editable;
        @Getter
        private final Inventory inventory;
        private MyScheduledTask refresher;
        private long lastEdit;
        private boolean dirty;

        Session(Player viewer, OfflinePlayer target, boolean editable) {
            this.viewer = viewer;
            this.target = target.getUniqueId();
            this.name = target.getName();
            this.editable = editable;
            this.inventory = Bukkit.createInventory(this, 54, Text.component("#38C1FCɪɴᴠѕᴇᴇ » " + name));
        }

        void fill(ItemStack[] items) {
            for (int view = 0; view < EDITABLE; view++) {
                inventory.setItem(view, items[toStore(view)]);
            }
            ItemStack filler = Items.grayPane();
            // Only the outer ring gets filler; the empty slots inside stay air. Clicks on
            // every slot from EDITABLE on are cancelled either way.
            for (int slot = EDITABLE; slot < 54; slot++) {
                inventory.setItem(slot, Menu.isOuter(slot, 54) ? filler : null);
            }
            Player online = Bukkit.getPlayer(target);
            inventory.setItem(INFO_SLOT, Items.head(target, name).name("#00FC88" + name)
                    .lore(online == null ? List.of("#FF5555Offline — edits apply when they join")
                            : List.of("#AAAAAAHealth: &f" + Math.round(online.getHealth()),
                            "#AAAAAAFood: &f" + online.getFoodLevel(),
                            "#AAAAAALevel: &f" + online.getLevel(),
                            editable ? "#00FC88You can edit" : "#FF5555View only"))
                    .build());
            if (viewer.hasPermission(LOCATION) && online != null) {
                inventory.setItem(LOCATION_SLOT, Items.of(Material.COMPASS).name("#38C1FCʟᴏᴄᴀᴛɪᴏɴ")
                        .lore("#AAAAAA" + StoredLocation.describe(online.getLocation()), "", "#FFFFFFClick to teleport").build());
            }
        }

        ItemStack[] contents() {
            ItemStack[] items = new ItemStack[InventoryStore.SIZE];
            for (int view = 0; view < EDITABLE; view++) {
                ItemStack item = inventory.getItem(view);
                items[toStore(view)] = item == null ? null : item.clone();
            }
            return items;
        }

        void open() {
            viewer.openInventory(inventory);
            Player online = Bukkit.getPlayer(target);
            if (online != null) {
                refresher = TaskManager.runTaskTimer(viewer, () -> {
                    Player live = Bukkit.getPlayer(target);
                    if (live == null || !viewer.isOnline() || viewer.getOpenInventory().getTopInventory() != inventory) {
                        stop();
                        return;
                    }
                    if (System.currentTimeMillis() - lastEdit > 300) {
                        fill(InventoryStore.capture(live.getInventory()));
                    }
                }, 10L, 10L);
            }
        }

        void edited() {
            lastEdit = System.currentTimeMillis();
            dirty = true;
            TaskManager.runTaskLater(viewer, () -> {
                Player live = Bukkit.getPlayer(target);
                if (live != null) {
                    InventoryStore.apply(live.getInventory(), contents());
                    dirty = false;
                }
            }, 1L);
        }

        void stop() {
            if (refresher != null) {
                refresher.cancel();
                refresher = null;
            }
        }

        void closed() {
            stop();
            if (dirty && Bukkit.getPlayer(target) == null) {
                store.writePending(target, contents());
                plugin.getMessages().send(viewer, "staff.offline-applied", "player", name);
            }
        }
    }

    void open(Player viewer, OfflinePlayer target) {
        Player online = target.getPlayer();
        boolean editable = viewer.hasPermission(EDIT)
                && !(online != null && !online.equals(viewer) && online.hasPermission(PREVENT));
        if (online != null) {
            Session session = new Session(viewer, target, editable);
            session.fill(InventoryStore.capture(online.getInventory()));
            session.open();
            return;
        }
        plugin.getDatabase().supply(() -> store.read(target.getUniqueId())).thenAccept(items -> TaskManager.runTask(viewer, () -> {
            if (items == null) {
                plugin.getMessages().send(viewer, "staff.invsee-no-data", "player", target.getName());
                return;
            }
            Session session = new Session(viewer, target, editable);
            session.fill(items);
            session.open();
        }));
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Session session)) {
            return;
        }
        int raw = event.getRawSlot();
        boolean inTop = raw < 54;
        if (inTop && raw == LOCATION_SLOT && session.viewer.hasPermission(LOCATION)) {
            event.setCancelled(true);
            Player online = Bukkit.getPlayer(session.target);
            if (online != null) {
                session.viewer.closeInventory();
                session.viewer.teleportAsync(online.getLocation());
            }
            return;
        }
        if (!session.editable || (inTop && raw >= EDITABLE)
                || event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true);
            return;
        }
        if (!inTop && event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            // Shift-clicking in would spill into the filler slots; place items by hand instead.
            event.setCancelled(true);
            return;
        }
        session.edited();
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder() instanceof Session session)) {
            return;
        }
        for (int raw : event.getRawSlots()) {
            if (raw < 54 && (!session.editable || raw >= EDITABLE)) {
                event.setCancelled(true);
                return;
            }
        }
        session.edited();
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof Session session) {
            session.closed();
        }
    }

    /** {@code /invsee <player>} */
    static final class Command extends StaffCommand {
        private final InvSee invSee = OpenDonut.getInstance().getStaff().getInvSee();

        Command() {
            super("invsee");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player viewer = player(ctx);
            if (viewer == null) {
                return;
            }
            if (argCount(ctx) < 1) {
                msg(viewer, "staff.invsee-usage");
                return;
            }
            known(ctx, arg(ctx, 0)).ifPresent(target -> invSee.open(viewer, target));
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
        }
    }
}
