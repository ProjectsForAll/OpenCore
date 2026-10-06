package gg.drak.opendonut.staff;

import gg.drak.opendonut.OpenDonut;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.util.Durations;
import gg.drak.opendonut.util.StoredLocation;
import gg.drak.opendonut.util.Text;
import host.plas.bou.commands.CommandContext;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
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
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;

/**
 * {@code /invsee <player>}. Online players are shown live in both directions; offline
 * players show their inventory from when they left, and edits apply at their next join.
 * Editing needs {@code donutsmpcore.staff.invsee.edit} and is refused for targets with
 * {@code donutsmpcore.staff.invsee.preventmodify}.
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
    private static final String EDIT = "donutsmpcore.staff.invsee.edit";
    private static final String PREVENT = "donutsmpcore.staff.invsee.preventmodify";
    private static final String LOCATION = "donutsmpcore.staff.invsee.location";
    private static final NamespacedKey PLACEHOLDER = new NamespacedKey(OpenDonut.getInstance(), "invsee_placeholder");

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

    private final OpenDonut plugin = OpenDonut.getInstance();
    private final InventoryStore store = OpenDonut.getInstance().getInventories();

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
            case HELMET -> Items.of(Material.CHAINMAIL_HELMET).name("#AAAAAANo helmet");
            case CHESTPLATE -> Items.of(Material.CHAINMAIL_CHESTPLATE).name("#AAAAAANo chestplate");
            case LEGGINGS -> Items.of(Material.CHAINMAIL_LEGGINGS).name("#AAAAAANo leggings");
            case BOOTS -> Items.of(Material.CHAINMAIL_BOOTS).name("#AAAAAANo boots");
            default -> Items.of(Material.SHIELD).name("#AAAAAANothing in off hand");
        };
        ItemStack item = icon.hideAttributes().build();
        item.editMeta(meta -> meta.getPersistentDataContainer().set(PLACEHOLDER, PersistentDataType.BYTE, (byte) 1));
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
            this.inventory = Bukkit.createInventory(this, 54, Text.component("#38C1FCɪɴᴠѕᴇᴇ » " + name));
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
            inventory.setItem(ENDER_SLOT, Items.of(Material.ENDER_CHEST).name("#00FC88ᴇɴᴅᴇʀ ᴄʜᴇѕᴛ")
                    .lore("#FFFFFFClick to open " + name + "'s ender chest").build());
            String where = online != null ? StoredLocation.describe(online.getLocation())
                    : offlineLocation != null ? offlineLocation.describe() + " #AAAAAA(last seen)" : null;
            inventory.setItem(LOCATION_SLOT, viewer.hasPermission(LOCATION) && where != null
                    ? Items.of(Material.MAP).name("#38C1FCʟᴏᴄᴀᴛɪᴏɴ")
                    .lore("#AAAAAA" + where, "", "#FFFFFFClick to teleport").build()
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
            Inventory top = online.getOpenInventory().getTopInventory();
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
            base.setData(DataComponentTypes.TOOLTIP_DISPLAY,
                    TooltipDisplay.tooltipDisplay().addHiddenComponents(DataComponentTypes.POTION_CONTENTS).build());
            Items item = Items.of(base).name("#00FC88ᴘᴏᴛɪᴏɴ ᴇꜰꜰᴇᴄᴛѕ");
            if (online == null) {
                return item.lore("#AAAAAAPlayer is offline").build();
            }
            List<String> lore = new ArrayList<>();
            for (PotionEffect effect : online.getActivePotionEffects()) {
                String type = effect.getType().getKey().getKey().replace('_', ' ');
                String time = effect.isInfinite() ? "∞" : Durations.formatShort(effect.getDuration() * 50L);
                lore.add("#FFFFFF" + type + " " + (effect.getAmplifier() + 1) + " #AAAAAA(" + time + ")");
            }
            if (lore.isEmpty()) {
                lore.add("#AAAAAANo active effects");
            }
            return item.lore(lore).build();
        }

        private ItemStack info(Player online) {
            Items head = Items.head(target, name).name("#00FC88" + name);
            String access = editable ? "#00FC88You can edit" : "#FF5555View only";
            if (online == null) {
                return head.lore("#FF5555Offline — edits apply when they join", access).build();
            }
            AttributeInstance max = online.getAttribute(Attribute.MAX_HEALTH);
            return head.lore(
                    "#AAAAAAHealth: &f" + Math.round(online.getHealth()) + "/" + Math.round(max == null ? 20 : max.getValue()),
                    "#AAAAAAFood: &f" + online.getFoodLevel() + " #AAAAAA(saturation " + Math.round(online.getSaturation()) + ")",
                    "#AAAAAALevel: &f" + online.getLevel(),
                    "#AAAAAAGame mode: &f" + online.getGameMode().name().toLowerCase(Locale.ROOT),
                    "#AAAAAAFlying: &f" + (online.isFlying() ? "yes" : online.getAllowFlight() ? "allowed" : "no"),
                    "",
                    access).build();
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
        if (!(event.getView().getTopInventory().getHolder() instanceof Session session)) {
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
        if (inTop && raw == LOCATION_SLOT && viewer.hasPermission(LOCATION)) {
            event.setCancelled(true);
            Player online = Bukkit.getPlayer(session.target);
            Location destination = online != null ? online.getLocation()
                    : session.offlineLocation != null ? session.offlineLocation.toLocation() : null;
            if (destination != null && destination.getWorld() != null) {
                TaskManager.runTask(viewer, () -> {
                    viewer.closeInventory();
                    viewer.teleportAsync(destination);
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
        if (!(event.getView().getTopInventory().getHolder() instanceof Session session)) {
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
