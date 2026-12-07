package gg.drak.opencore.staff;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.util.Keys;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.config.Lang;
import gg.drak.opencore.gui.Items;
import gg.drak.opencore.util.Durations;
import gg.drak.opencore.util.StoredLocation;
import gg.drak.opencore.util.Text;
import host.plas.bou.commands.CommandContext;
import gg.drak.opencore.util.Compat;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;

/**
 * {@code /invsee <player>}. Online players are shown live in both directions; offline
 * players show their inventory from when they left, and edits apply at their next join.
 * Editing needs {@code opencore.staff.invsee.edit} and is refused for targets with
 * {@code opencore.staff.invsee.preventmodify}.
 *
 * <p>Layout, CMI style:
 * <pre>
 *  row 1:    helmet, leggings, off hand, -, location, ender chest, craft 1, craft 2, craft result
 *  row 2:    chestplate, boots, cursor, potion effects, info, -, craft 3, craft 4, -
 *  rows 3-5: storage
 *  row 6:    hotbar
 * </pre>
 * Armour, off hand and the target's cursor swap with the viewer's cursor on click; the
 * crafting grid is shown but not editable.
 */
final class InvSee implements Listener {
    private static final String EDIT = "opencore.commands.invsee.edit";
    private static final String PREVENT = "opencore.commands.invsee.preventmodify";
    private static final String LOCATION = "opencore.commands.invsee.location";
    private static final NamespacedKey PLACEHOLDER = Keys.of("invsee_placeholder");

    private static final int HELMET = 0;
    private static final int LEGGINGS = 1;
    private static final int OFF_HAND = 2;
    private static final int LOCATION_SLOT = 4;
    private static final int ENDER_SLOT = 5;
    private static final int CRAFT_RESULT = 8;
    private static final int CHESTPLATE = 9;
    private static final int BOOTS = 10;
    private static final int CURSOR = 11;
    private static final int POTIONS = 12;
    private static final int INFO = 13;
    /** Crafting-grid view slots, in the order of the crafting inventory's matrix (slots 1-4). */
    private static final int[] CRAFT_GRID = {6, 7, 15, 16};
    private static final int[] FILLER = {3, 14, 17};
    private static final int STORAGE_START = 18;

    private final OpenCore plugin = OpenCore.getInstance();
    private final InventoryStore store = OpenCore.getInstance().getInventories();

    /**
     * Maps a view slot to the player-inventory layout used by {@link InventoryStore}, or -1
     * for a slot that holds no inventory item.
     */
    private static int toStore(int view) {
        if (view >= 45) {
            return view - 45;
        }
        if (view >= STORAGE_START) {
            return view - 9;
        }
        return switch (view) {
            case BOOTS -> 36;
            case LEGGINGS -> 37;
            case CHESTPLATE -> 38;
            case HELMET -> 39;
            case OFF_HAND -> 40;
            default -> -1;
        };
    }

    /** Armour and off hand: a click swaps the slot with the viewer's cursor. */
    private static boolean isEquipment(int view) {
        return view == HELMET || view == LEGGINGS || view == CHESTPLATE || view == BOOTS || view == OFF_HAND;
    }

    /** The icon shown in an empty armour or off-hand slot; it never counts as an item. */
    private static ItemStack placeholder(int view) {
        Items icon = switch (view) {
            case HELMET -> Items.of(Material.CHAINMAIL_HELMET).name(Lang.text("menus.invsee.empty.helmet"));
            case CHESTPLATE -> Items.of(Material.CHAINMAIL_CHESTPLATE).name(Lang.text("menus.invsee.empty.chestplate"));
            case LEGGINGS -> Items.of(Material.CHAINMAIL_LEGGINGS).name(Lang.text("menus.invsee.empty.leggings"));
            case BOOTS -> Items.of(Material.CHAINMAIL_BOOTS).name(Lang.text("menus.invsee.empty.boots"));
            default -> Items.of(Material.SHIELD).name(Lang.text("menus.invsee.empty.off-hand"));
        };
        ItemStack item = icon.hideAttributes().build();
        Compat.editMeta(item, meta -> meta.getPersistentDataContainer().set(PLACEHOLDER, PersistentDataType.BYTE, (byte) 1));
        return item;
    }

    private static boolean isPlaceholder(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(PLACEHOLDER, PersistentDataType.BYTE);
    }

    private static ItemStack emptyToNull(ItemStack item) {
        return item == null || item.getType().isAir() || item.getAmount() <= 0 || isPlaceholder(item) ? null : item;
    }

    private static ItemStack copy(ItemStack item) {
        ItemStack real = emptyToNull(item);
        return real == null ? null : real.clone();
    }

    final class Session implements InventoryHolder {
        private final Player viewer;
        private final UUID target;
        private final String name;
        private final boolean editable;
        @Getter
        private final Inventory inventory;
        /** Where an offline target logged out (or is queued to arrive); null while online. */
        private StoredLocation offlineLocation;
        private MyScheduledTask refresher;
        private long lastEdit;
        private boolean dirty;

        Session(Player viewer, OfflinePlayer target, boolean editable) {
            this.viewer = viewer;
            this.target = target.getUniqueId();
            this.name = target.getName();
            this.editable = editable;
            this.inventory = Bukkit.createInventory(this, 54, Text.legacy(Lang.text("menus.invsee.title", "player", name)));
        }

        void fill(ItemStack[] items) {
            for (int view = 0; view < 54; view++) {
                int index = toStore(view);
                if (index < 0) {
                    continue;
                }
                ItemStack item = copy(items[index]);
                inventory.setItem(view, item == null && isEquipment(view) ? placeholder(view) : item);
            }
            Player online = Bukkit.getPlayer(target);
            ItemStack filler = Items.grayPane();
            for (int slot : FILLER) {
                inventory.setItem(slot, filler);
            }
            inventory.setItem(ENDER_SLOT, Items.of(Material.ENDER_CHEST).name(Lang.text("menus.invsee.ender-chest.name"))
                    .lore(Lang.lines("menus.invsee.ender-chest.lore", "player", name)).build());
            String where = online != null ? StoredLocation.describe(online.getLocation())
                    : offlineLocation != null ? Lang.text("menus.invsee.location.last-seen", "location", offlineLocation.describe()) : null;
            inventory.setItem(LOCATION_SLOT, PermissionHelper.has(viewer, LOCATION) && where != null
                    ? Items.of(Material.MAP).name(Lang.text("menus.invsee.location.name"))
                    .lore(Lang.lines("menus.invsee.location.lore", "location", where)).build()
                    : filler);

            ItemStack[] crafting = online == null ? null : crafting(online);
            inventory.setItem(CRAFT_RESULT, crafting == null ? filler : crafting[0]);
            for (int i = 0; i < CRAFT_GRID.length; i++) {
                inventory.setItem(CRAFT_GRID[i], crafting == null ? filler : crafting[i + 1]);
            }
            inventory.setItem(CURSOR, online == null ? filler : copy(online.getItemOnCursor()));
            inventory.setItem(POTIONS, potions(online));
            inventory.setItem(INFO, info(online));
        }

        /** The target's 2x2 crafting inventory (result first), or null while another inventory is open. */
        private ItemStack[] crafting(Player online) {
            Inventory top = Compat.topInventory(online);
            if (top.getType() != InventoryType.CRAFTING || top.getSize() < 5) {
                return null;
            }
            ItemStack[] out = new ItemStack[5];
            for (int i = 0; i < 5; i++) {
                out[i] = copy(top.getItem(i));
            }
            return out;
        }

        private ItemStack potions(Player online) {
            ItemStack base = new ItemStack(Material.POTION);
            ItemFlag hideContents = Compat.itemFlag("HIDE_ADDITIONAL_TOOLTIP", "HIDE_POTION_EFFECTS");
            if (hideContents != null) {
                Compat.editMeta(base, meta -> meta.addItemFlags(hideContents));
            }
            Items item = Items.of(base).name(Lang.text("menus.invsee.effects.name"));
            if (online == null) {
                return item.lore(Lang.lines("menus.invsee.effects.offline-lore")).build();
            }
            List<String> lore = new ArrayList<>();
            for (PotionEffect effect : online.getActivePotionEffects()) {
                String type = effect.getType().getKey().getKey().replace('_', ' ');
                String time = effect.isInfinite() ? "∞" : Durations.formatShort(effect.getDuration() * 50L);
                lore.add(Lang.text("menus.invsee.effects.effect", "effect", type, "level", effect.getAmplifier() + 1, "time", time));
            }
            if (lore.isEmpty()) {
                lore.addAll(Lang.lines("menus.invsee.effects.none-lore"));
            }
            return item.lore(lore).build();
        }

        private ItemStack info(Player online) {
            Items head = Items.head(target, name).name(Lang.text("menus.invsee.info.name", "player", name));
            String access = Lang.either(editable, "menus.invsee.info.editable", "menus.invsee.info.view-only");
            if (online == null) {
                return head.lore(Lang.lines("menus.invsee.info.offline-lore", "access", access)).build();
            }
            AttributeInstance max = online.getAttribute(Compat.maxHealth());
            String flying = Lang.text(online.isFlying() ? "menus.invsee.info.flying-yes"
                    : online.getAllowFlight() ? "menus.invsee.info.flying-allowed" : "menus.invsee.info.flying-no");
            return head.lore(Lang.lines("menus.invsee.info.lore",
                    "health", Math.round(online.getHealth()), "max_health", Math.round(max == null ? 20 : max.getValue()),
                    "food", online.getFoodLevel(), "saturation", Math.round(online.getSaturation()),
                    "level", online.getLevel(), "gamemode", online.getGameMode().name().toLowerCase(Locale.ROOT),
                    "flying", flying, "access", access)).build();
        }

        ItemStack[] contents() {
            ItemStack[] items = new ItemStack[InventoryStore.SIZE];
            for (int view = 0; view < 54; view++) {
                int index = toStore(view);
                if (index >= 0) {
                    items[index] = copy(inventory.getItem(view));
                }
            }
            return items;
        }

        /** Swaps the viewer's cursor with an armour or off-hand slot. */
        void swapEquipment(int view) {
            ItemStack slot = copy(inventory.getItem(view));
            ItemStack cursor = copy(viewer.getItemOnCursor());
            if (slot == null && cursor == null) {
                return;
            }
            inventory.setItem(view, cursor == null ? placeholder(view) : cursor);
            viewer.setItemOnCursor(slot);
            edited();
        }

        /** Swaps the viewer's cursor with the target's. Online targets only. */
        void swapCursor() {
            Player live = Bukkit.getPlayer(target);
            if (live == null) {
                return;
            }
            ItemStack theirs = copy(live.getItemOnCursor());
            ItemStack mine = copy(viewer.getItemOnCursor());
            if (theirs == null && mine == null) {
                return;
            }
            live.setItemOnCursor(mine);
            viewer.setItemOnCursor(theirs);
            inventory.setItem(CURSOR, copy(mine));
        }

        void open() {
            viewer.openInventory(inventory);
            Player online = Bukkit.getPlayer(target);
            if (online != null) {
                refresher = TaskManager.runTaskTimer(viewer, () -> {
                    Player live = Bukkit.getPlayer(target);
                    if (live == null || !viewer.isOnline() || Compat.topInventory(viewer) != inventory) {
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
        boolean editable = PermissionHelper.has(viewer, EDIT)
                && !(online != null && !online.equals(viewer) && PermissionHelper.has(online, PREVENT));
        if (online != null) {
            Session session = new Session(viewer, target, editable);
            session.fill(InventoryStore.capture(online.getInventory()));
            session.open();
            return;
        }
        UUID uuid = target.getUniqueId();
        plugin.getDatabase().supply(() -> new OfflineData(store.read(uuid), plugin.getLocations().offlineLocation(uuid)))
                .thenAccept(data -> TaskManager.runTask(viewer, () -> {
                    if (data.items() == null) {
                        plugin.getMessages().send(viewer, "staff.invsee-no-data", "player", target.getName());
                        return;
                    }
                    Session session = new Session(viewer, target, editable);
                    session.offlineLocation = data.location();
                    session.fill(data.items());
                    session.open();
                }));
    }

    private record OfflineData(ItemStack[] items, StoredLocation location) {
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Session session)) {
            return;
        }
        int raw = event.getRawSlot();
        boolean inTop = raw < 54;
        // Buttons close this view, which Bukkit forbids inside the click event, so they run a tick later.
        Player viewer = session.viewer;
        if (inTop && raw == ENDER_SLOT) {
            event.setCancelled(true);
            TaskManager.runTask(viewer, () -> {
                viewer.closeInventory();
                viewer.performCommand("enderchest " + session.name);
            });
            return;
        }
        if (inTop && raw == LOCATION_SLOT && PermissionHelper.has(viewer, LOCATION)) {
            event.setCancelled(true);
            Player online = Bukkit.getPlayer(session.target);
            Location destination = online != null ? online.getLocation()
                    : session.offlineLocation != null ? session.offlineLocation.toLocation() : null;
            if (destination != null && destination.getWorld() != null) {
                TaskManager.runTask(viewer, () -> {
                    viewer.closeInventory();
                    Compat.teleportAsync(viewer, destination);
                });
            }
            return;
        }
        if (!session.editable || event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true);
            return;
        }
        if (inTop && raw < STORAGE_START) {
            // The top two rows are never moved by vanilla: equipment and the cursor swap by
            // hand on a plain click, and everything else is display only.
            event.setCancelled(true);
            boolean plainClick = event.getClick() == ClickType.LEFT || event.getClick() == ClickType.RIGHT;
            if (plainClick && isEquipment(raw)) {
                session.swapEquipment(raw);
            } else if (plainClick && raw == CURSOR) {
                session.swapCursor();
            }
            return;
        }
        if (!inTop && event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            // Shift-clicking in would land in the first empty top slot, which can be the
            // crafting grid or the cursor slot; place items by hand instead.
            event.setCancelled(true);
            return;
        }
        session.edited();
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getInventory().getHolder() instanceof Session session)) {
            return;
        }
        for (int raw : event.getRawSlots()) {
            if (raw < 54 && (!session.editable || raw < STORAGE_START)) {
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
        private final InvSee invSee = OpenCore.getInstance().getStaff().getInvSee();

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
            known(ctx, arg(ctx, 0)).ifPresent(target -> {
                // The view mirrors the target's inventory, so opening your own would let
                // items be copied between the mirror and the real slots.
                if (target.getUniqueId().equals(viewer.getUniqueId())) {
                    msg(viewer, "staff.invsee-self");
                    return;
                }
                invSee.open(viewer, target);
            });
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            return argCount(ctx) == 1 ? onlineNames(arg(ctx, 0)) : List.of();
        }
    }
}
