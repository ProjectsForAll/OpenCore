package gg.drak.opendonut.backup;

import gg.drak.opendonut.DonutSMPCore;
import gg.drak.opendonut.command.OdCommand;
import gg.drak.opendonut.core.Module;
import gg.drak.opendonut.gui.Items;
import gg.drak.opendonut.gui.Menu;
import gg.drak.opendonut.gui.PagedMenu;
import gg.drak.opendonut.staff.InventoryStore;
import gg.drak.opendonut.util.ItemCodec;
import host.plas.bou.commands.CommandContext;
import host.plas.bou.scheduling.TaskManager;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Inventory snapshots for staff rollbacks. A snapshot (inventory, armour, off hand and
 * XP level) is taken on the triggers enabled under {@code inventory-backup}, in worlds
 * not on its blacklist; each player keeps the newest {@code max-snapshots-per-player}.
 * {@code /donutinvs restore <player>} browses them.
 */
public final class InventoryBackupModule implements Module, Listener {
    private final DonutSMPCore plugin;
    private String table;

    public InventoryBackupModule(DonutSMPCore plugin) {
        this.plugin = plugin;
    }

    record Snapshot(long id, UUID uuid, String world, String trigger, int level, long created) {
    }

    @Override
    public void enable() {
        table = plugin.database().table("inventory_backups");
        plugin.database().schema("CREATE TABLE IF NOT EXISTS " + table + " (" + plugin.database().autoIncrementKey("id") + ", "
                + "uuid VARCHAR(36) NOT NULL, world VARCHAR(64) NOT NULL, trigger_name VARCHAR(16) NOT NULL, "
                + "contents LONGTEXT NOT NULL, level INT NOT NULL, created BIGINT NOT NULL)");
        plugin.database().tryStatement("CREATE INDEX " + table + "_uuid ON " + table + " (uuid)");
        plugin.registerListener(this);
        new RestoreCommand();
    }

    private boolean active(Player player, String trigger) {
        return plugin.conf().feature("inventory-backup")
                && plugin.conf().bool("inventory-backup.save-on-" + trigger, true)
                && !plugin.conf().yaml().getStringList("inventory-backup.world-blacklist").contains(player.getWorld().getName());
    }

    /** Takes a snapshot now. Main thread. */
    public void snapshot(Player player, String trigger) {
        ItemStack[] items = InventoryStore.capture(player.getInventory());
        if (ItemCodec.isEmpty(items)) {
            return;
        }
        UUID uuid = player.getUniqueId();
        String encoded = ItemCodec.encode(items);
        String world = player.getWorld().getName();
        int level = player.getLevel();
        long now = System.currentTimeMillis();
        int keep = Math.max(1, plugin.conf().integer("inventory-backup.max-snapshots-per-player", 100));
        plugin.database().run(() -> {
            plugin.database().update("INSERT INTO " + table + " (uuid, world, trigger_name, contents, level, created) "
                    + "VALUES (?, ?, ?, ?, ?, ?)", uuid, world, trigger, encoded, level, now);
            List<Long> ids = plugin.database().query("SELECT id FROM " + table + " WHERE uuid = ? ORDER BY created DESC",
                    row -> row.getLong(1), uuid);
            for (int i = keep; i < ids.size(); i++) {
                plugin.database().update("DELETE FROM " + table + " WHERE id = ?", ids.get(i));
            }
        });
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (active(player, "join")) {
            // One tick later, after any pending staff edits have been applied.
            TaskManager.runTaskLater(player, () -> snapshot(player, "join"), 1L);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        if (active(event.getPlayer(), "leave")) {
            snapshot(event.getPlayer(), "leave");
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDeath(PlayerDeathEvent event) {
        if (active(event.getEntity(), "death")) {
            snapshot(event.getEntity(), "death");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(PlayerChangedWorldEvent event) {
        if (active(event.getPlayer(), "world-change")) {
            snapshot(event.getPlayer(), "world");
        }
    }

    // ---- restore ------------------------------------------------------------------------

    private List<Snapshot> list(UUID uuid) {
        return plugin.database().query("SELECT id, uuid, world, trigger_name, level, created FROM " + table
                        + " WHERE uuid = ? ORDER BY created DESC",
                row -> new Snapshot(row.getLong(1), UUID.fromString(row.getString(2)), row.getString(3),
                        row.getString(4), row.getInt(5), row.getLong(6)), uuid);
    }

    private ItemStack[] contents(long id) {
        return plugin.database().queryOne("SELECT contents FROM " + table + " WHERE id = ?",
                row -> ItemCodec.decode(row.getString(1), InventoryStore.SIZE), id).orElse(new ItemStack[InventoryStore.SIZE]);
    }

    private static String time(long millis) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(millis));
    }

    /** {@code /donutinvs restore <player>} */
    private final class RestoreCommand extends OdCommand {
        RestoreCommand() {
            super(InventoryBackupModule.this.plugin, "donutinvs", "inventory-backup");
        }

        @Override
        protected void execute(CommandContext ctx) {
            Player staff = player(ctx);
            if (staff == null) {
                return;
            }
            if (!arg(ctx, 0).equalsIgnoreCase("restore") || argCount(ctx) < 2) {
                msg(staff, "backup.usage");
                return;
            }
            OfflinePlayer target = known(ctx, arg(ctx, 1)).orElse(null);
            if (target == null) {
                return;
            }
            plugin.database().supply(() -> list(target.getUniqueId()))
                    .thenAccept(snapshots -> new SnapshotList(staff, target, snapshots).open());
        }

        @Override
        protected List<String> complete(CommandContext ctx) {
            if (argCount(ctx) == 1) {
                return filter(List.of("restore"), arg(ctx, 0));
            }
            return argCount(ctx) == 2 ? onlineNames(arg(ctx, 1)) : List.of();
        }
    }

    private final class SnapshotList extends PagedMenu<Snapshot> {
        private final OfflinePlayer target;
        private final List<Snapshot> snapshots;

        SnapshotList(Player staff, OfflinePlayer target, List<Snapshot> snapshots) {
            super(staff, "#38C1FCʙᴀᴄᴋᴜᴘѕ » " + target.getName(), 6);
            this.target = target;
            this.snapshots = snapshots;
        }

        @Override
        protected List<Snapshot> entries() {
            return snapshots;
        }

        @Override
        protected int[] contentSlots() {
            return allButBottom(6);
        }

        @Override
        protected void drawChrome() {
            for (int slot = 45; slot < 54; slot++) {
                set(slot, Items.blackPane());
            }
            if (snapshots.isEmpty()) {
                set(22, Items.of(Material.BARRIER).name("#FF5555No backups").build());
            }
        }

        @Override
        protected ItemStack render(Snapshot snapshot) {
            Material icon = switch (snapshot.trigger()) {
                case "death" -> Material.SKELETON_SKULL;
                case "join" -> Material.LIME_DYE;
                case "leave" -> Material.RED_DYE;
                default -> Material.ENDER_PEARL;
            };
            return Items.of(icon).name("#38C1FC" + time(snapshot.created()))
                    .lore("#AAAAAATrigger: &f" + snapshot.trigger(), "#AAAAAAWorld: &f" + snapshot.world(),
                            "#AAAAAALevel: &f" + snapshot.level(), "", "#FFFFFFClick to preview")
                    .build();
        }

        @Override
        protected void onClick(Snapshot snapshot, InventoryClickEvent event) {
            plugin.database().supply(() -> contents(snapshot.id()))
                    .thenAccept(items -> new Preview(getPlayer(), target, snapshot, items, this).open());
        }
    }

    /** One snapshot's items, with restore and copy buttons. */
    private final class Preview extends Menu {
        private final OfflinePlayer target;
        private final Snapshot snapshot;
        private final ItemStack[] items;
        private final SnapshotList back;

        Preview(Player staff, OfflinePlayer target, Snapshot snapshot, ItemStack[] items, SnapshotList back) {
            super(staff, "#38C1FC" + time(snapshot.created()).substring(0, 16), 6);
            this.target = target;
            this.snapshot = snapshot;
            this.items = items;
            this.back = back;
        }

        @Override
        protected void draw() {
            for (int i = 0; i < 36; i++) {
                int view = i < 9 ? 27 + i : i - 9;
                if (items[i] != null) {
                    set(view, items[i].clone());
                }
            }
            for (int i = 36; i < 41; i++) {
                if (items[i] != null) {
                    set(i, items[i].clone());
                }
            }
            for (int slot = 41; slot < 54; slot++) {
                set(slot, Items.grayPane());
            }
            set(45, Items.back(), Click.of(back::open));
            set(49, Items.of(Material.LIME_STAINED_GLASS_PANE).name("#00FC88ʀᴇѕᴛᴏʀᴇ")
                    .lore("#AAAAAAReplace " + target.getName() + "'s inventory", "#AAAAAAwith this snapshot (shift-click)").build(),
                    event -> {
                        if (!event.isShiftClick()) {
                            return;
                        }
                        Player online = target.getPlayer();
                        if (online != null) {
                            InventoryStore.apply(online.getInventory(), items);
                            online.setLevel(snapshot.level());
                            msg("backup.restored", "player", target.getName());
                        } else {
                            plugin.inventories().writePending(target.getUniqueId(), items);
                            msg("staff.offline-applied", "player", target.getName());
                        }
                        getPlayer().closeInventory();
                    });
            set(51, Items.of(Material.CHEST).name("#FFED6Aɢɪᴠᴇ ᴍᴇ ᴀ ᴄᴏᴘʏ").lore("#AAAAAAPut copies in your inventory").build(),
                    Click.of(() -> {
                        for (ItemStack item : ItemCodec.nonEmpty(items)) {
                            getPlayer().getInventory().addItem(item.clone()).values()
                                    .forEach(left -> getPlayer().getWorld().dropItem(getPlayer().getLocation(), left));
                        }
                        msg("backup.copied");
                    }));
        }

        private void msg(String path, Object... placeholders) {
            plugin.messages().send(getPlayer(), path, placeholders);
        }
    }

    /** Removes every snapshot of a player (used by {@code /wipe}). */
    public void wipe(UUID uuid) {
        plugin.database().run(() -> plugin.database().update("DELETE FROM " + table + " WHERE uuid = ?", uuid));
    }

}
