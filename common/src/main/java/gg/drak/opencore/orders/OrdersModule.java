package gg.drak.opencore.orders;

import gg.drak.opencore.util.PermissionHelper;
import gg.drak.opencore.config.Layouts;
import gg.drak.opencore.util.Compat;
import org.bukkit.Material;
import gg.drak.opencore.OpenCore;
import gg.drak.opencore.core.Module;
import gg.drak.opencore.database.Database;
import gg.drak.opencore.settings.Setting;
import gg.drak.opencore.util.Durations;
import gg.drak.opencore.util.ItemCodec;
import gg.drak.opencore.util.Numbers;
import gg.drak.opencore.util.Text;
import host.plas.bou.libs.usched.scheduling.tasks.MyScheduledTask;
import host.plas.bou.scheduling.TaskManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import lombok.Getter;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.permissions.PermissionAttachmentInfo;

/**
 * Buy orders. A player posts "buying N of an item at $X each" and the full price is taken
 * from them right away; other players hand items over through a delivery chest and are
 * paid from that money as soon as the delivery is saved; the owner collects the items
 * from their orders menu whenever they like.
 *
 * <p>Money and items only move after the database agrees: a delivery is recorded before
 * the deliverer is paid, and a collection is recorded before the items are handed out,
 * with the in-memory change undone if the write fails. Cancelling or expiring an order
 * refunds whatever money it still holds; delivered items stay collectable either way.
 */
public final class OrdersModule implements Module, Listener {
    public static final String ADMIN_PERMISSION = "opencore.commands.order.admin";
    private static final String LIMIT_PREFIX = "opencore.orders.limit.";
    private static final long EXPIRY_CHECK_TICKS = 20L * 30;
    private static final int DELIVERY_SLOTS = 36;

    private final OpenCore plugin = OpenCore.getInstance();
    private final Map<Long, Order> orders = new ConcurrentHashMap<>();
    private String table;
    private MyScheduledTask expiryTask;

    @Override
    public void enable() {
        Database db = plugin.getDatabase();
        table = db.table("orders");
        db.schema("CREATE TABLE IF NOT EXISTS " + table + " (" + db.autoIncrementKey("order_id") + ", "
                + "owner VARCHAR(36) NOT NULL, owner_name VARCHAR(16) NOT NULL, item TEXT NOT NULL, amount INT NOT NULL, "
                + "price_each DOUBLE NOT NULL, delivered INT NOT NULL DEFAULT 0, collected INT NOT NULL DEFAULT 0, "
                + "escrow DOUBLE NOT NULL DEFAULT 0, status VARCHAR(16) NOT NULL, created_at BIGINT NOT NULL, "
                + "expires_at BIGINT NOT NULL)");
        db.tryStatement("CREATE INDEX " + table + "_owner ON " + table + " (owner)");
        load();
        plugin.registerListener(this);
        expiryTask = TaskManager.runTaskTimer(this::expireDue, EXPIRY_CHECK_TICKS, EXPIRY_CHECK_TICKS);
        new OrderCommand();
        plugin.getStaff().addWipePart(Material.WRITABLE_BOOK, "orders", player -> wipe(player.getUniqueId()));
    }

    @Override
    public void disable() {
        if (expiryTask != null) {
            expiryTask.cancel();
            expiryTask = null;
        }
        // Closing a delivery chest processes it, so nothing handed over is left in limbo.
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (Compat.topInventory(player).getHolder() instanceof DeliveryChest) {
                player.closeInventory();
            }
        }
    }

    /** Re-reads every order, for when rows were written behind the module's back (a data import). */
    @Override
    public void reloadStoredData() {
        load();
    }

    private void load() {
        Map<Long, Order> fresh = new ConcurrentHashMap<>();
        List<Long> spent = new ArrayList<>();
        plugin.getDatabase().query("SELECT order_id, owner, owner_name, item, amount, price_each, delivered, collected, escrow, "
                + "status, created_at, expires_at FROM " + table, row -> {
            long id = row.getLong(1);
            try {
                Order order = new Order(id, UUID.fromString(row.getString(2)), row.getString(3),
                        ItemCodec.decodeOne(row.getString(4)), row.getInt(5), row.getDouble(6), row.getLong(11),
                        row.getLong(12), row.getInt(7), row.getInt(8), row.getDouble(9), OrderStatus.valueOf(row.getString(10)));
                if (order.isSpent()) {
                    spent.add(id);
                } else {
                    fresh.put(id, order);
                }
            } catch (RuntimeException exception) {
                plugin.logSevere("Skipping unreadable order #" + id + "; its row is left untouched.", exception);
            }
            return null;
        });
        orders.clear();
        orders.putAll(fresh);
        for (long id : spent) {
            plugin.getDatabase().run(() -> plugin.getDatabase().update("DELETE FROM " + table + " WHERE order_id = ?", id));
        }
    }

    /**
     * Queues the write for the order's current state; call while holding the order's lock
     * so writes keep the order of the changes. A spent order's row is deleted instead.
     */
    private CompletableFuture<Integer> persist(Order order) {
        Database db = plugin.getDatabase();
        long id = order.getId();
        if (order.isSpent()) {
            orders.remove(id);
            return db.supply(() -> db.update("DELETE FROM " + table + " WHERE order_id = ?", id));
        }
        orders.putIfAbsent(id, order);
        int delivered = order.getDelivered();
        int collected = order.getCollected();
        double escrow = order.getEscrow();
        OrderStatus status = order.getStatus();
        return db.supply(() -> db.update("UPDATE " + table + " SET delivered = ?, collected = ?, escrow = ?, status = ? "
                + "WHERE order_id = ?", delivered, collected, escrow, status, id));
    }

    // ---- lookups ------------------------------------------------------------------------------

    /** Orders taking deliveries right now. */
    public List<Order> open() {
        long now = System.currentTimeMillis();
        return orders.values().stream().filter(order -> order.isOpen(now)).toList();
    }

    /** A player's orders, newest first. */
    public List<Order> ownedBy(UUID owner) {
        List<Order> out = new ArrayList<>();
        for (Order order : orders.values()) {
            if (order.getOwner().equals(owner)) {
                out.add(order);
            }
        }
        out.sort(Comparator.comparingLong(Order::getCreatedAt).reversed());
        return out;
    }

    public Order get(long id) {
        return orders.get(id);
    }

    /**
     * Order slots a player is using: every order of theirs still held, meaning active ones
     * and closed ones with delivered items not yet collected. A slot frees up once its order
     * is spent (closed with everything collected), which is when it leaves {@link #orders}.
     */
    public int usedSlots(UUID owner) {
        return (int) orders.values().stream()
                .filter(order -> order.getOwner().equals(owner) && !order.isSpent()).count();
    }

    /**
     * The highest {@code opencore.orders.limit.<n>} the player holds (also under its former
     * name {@code donutsmpcore.orders.limit.<n>}), or {@code orders.default-limit} when they
     * hold none. A node replaces the default rather than adding to it, so it can lower it too.
     */
    public int limit(Player player) {
        int limit = -1;
        for (PermissionAttachmentInfo info : player.getEffectivePermissions()) {
            String node = PermissionHelper.modern(info.getPermission());
            if (info.getValue() && node.startsWith(LIMIT_PREFIX)) {
                try {
                    limit = Math.max(limit, Integer.parseInt(node.substring(LIMIT_PREFIX.length())));
                } catch (NumberFormatException ignored) {
                    // Not a number; the node grants nothing.
                }
            }
        }
        return limit >= 0 ? limit : Math.max(0, plugin.getConf().integer("orders.default-limit", 1));
    }

    // ---- creating ---------------------------------------------------------------------------

    /** Posts an order for {@code amount} of {@code item} at {@code priceEach}, taking the full price now. */
    public void create(Player player, ItemStack item, int amount, double priceEach) {
        if (item == null || Compat.isEmpty(item)) {
            send(player, "orders.no-item");
            return;
        }
        if (!plugin.getEconomy().available()) {
            send(player, "orders.no-economy");
            return;
        }
        int maxAmount = plugin.getConf().integer("orders.max-amount", 100_000);
        if (amount < 1 || amount > maxAmount) {
            send(player, "orders.bad-amount", "max", Numbers.grouped(maxAmount));
            return;
        }
        double price = Math.round(priceEach * 100.0D) / 100.0D;
        double minPrice = plugin.getConf().decimal("orders.min-price-each", 1.0D);
        if (!Double.isFinite(price) || price < minPrice || price <= 0.0D) {
            send(player, "orders.bad-price", "min", Numbers.money(minPrice));
            return;
        }
        double total = price * amount;
        if (!Double.isFinite(total)) {
            send(player, "orders.bad-price", "min", Numbers.money(minPrice));
            return;
        }
        int limit = limit(player);
        if (usedSlots(player.getUniqueId()) >= limit) {
            send(player, "orders.limit-reached", "limit", limit);
            return;
        }
        if (!plugin.getEconomy().withdraw(player, total)) {
            send(player, "orders.insufficient", "total", Numbers.money(total));
            return;
        }
        ItemStack template = Compat.asOne(item);
        String encoded = ItemCodec.encodeOne(template);
        UUID owner = player.getUniqueId();
        String name = player.getName();
        long now = System.currentTimeMillis();
        long expiresAt = now + expiration();
        Database db = plugin.getDatabase();
        db.supply(() -> db.insert("INSERT INTO " + table + " (owner, owner_name, item, amount, price_each, delivered, collected, "
                        + "escrow, status, created_at, expires_at) VALUES (?, ?, ?, ?, ?, 0, 0, ?, ?, ?, ?)",
                owner, name, encoded, amount, price, total, OrderStatus.ACTIVE, now, expiresAt))
                .whenComplete((id, error) -> {
                    if (error != null || id == null || id < 0L) {
                        plugin.getEconomy().deposit(player, total);
                        send(player, "orders.failed");
                        return;
                    }
                    orders.put(id, new Order(id, owner, name, template, amount, price, now, expiresAt, 0, 0, total, OrderStatus.ACTIVE));
                    send(player, "orders.created", "amount", Numbers.grouped(amount), "item", itemName(template),
                            "price", Numbers.money(price), "total", Numbers.money(total));
                });
    }

    private long expiration() {
        long millis = Durations.tryParseMillis(plugin.getConf().string("orders.expiration", "7d"));
        return millis > 0L ? millis : 7L * 86_400_000L;
    }

    // ---- delivering --------------------------------------------------------------------------

    /** Opens a delivery chest for {@code order}; whatever is in it when closed is delivered. */
    public void openDelivery(Player player, Order order) {
        if (order.getOwner().equals(player.getUniqueId())) {
            send(player, "orders.own-order");
            return;
        }
        if (!order.isOpen(System.currentTimeMillis())) {
            send(player, "orders.closed");
            return;
        }
        String title = Layouts.text(plugin.getFiles().get("guis/orders.yml"), "deliver-title", "&#00FC88ᴅᴇʟɪᴠᴇʀ %item%")
                .replace("%item%", Text.strip(itemName(order.getTemplate())));
        player.openInventory(new DeliveryChest(order, title).getInventory());
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof DeliveryChest chest && event.getPlayer() instanceof Player player) {
            deliver(player, chest);
        }
    }

    private void deliver(Player player, DeliveryChest chest) {
        Order order = chest.order;
        List<ItemStack> rejected = new ArrayList<>();
        int offered = 0;
        for (ItemStack item : chest.getInventory().getContents()) {
            if (item == null || Compat.isEmpty(item)) {
                continue;
            }
            if (order.matches(item)) {
                offered += item.getAmount();
            } else {
                rejected.add(item);
            }
        }
        chest.getInventory().clear();
        if (offered == 0) {
            give(player, rejected);
            return;
        }
        Order.Fill fill;
        CompletableFuture<Integer> saved = null;
        synchronized (order) {
            fill = order.fill(offered, System.currentTimeMillis());
            if (fill != null) {
                saved = persist(order);
            }
        }
        int accepted = fill == null ? 0 : fill.accepted();
        rejected.addAll(copies(order.getTemplate(), offered - accepted));
        give(player, rejected);
        if (fill == null) {
            send(player, "orders.closed");
            return;
        }
        if (offered > accepted) {
            send(player, "orders.returned-extra", "amount", Numbers.grouped(offered - accepted));
        }
        saved.whenComplete((rows, error) -> {
            if (error != null) {
                synchronized (order) {
                    order.undo(fill);
                    persist(order);
                }
                returnLater(player, copies(order.getTemplate(), accepted));
                send(player, "orders.failed");
                return;
            }
            if (!plugin.getEconomy().deposit(player, fill.payout())) {
                plugin.logSevere("Could not pay " + player.getName() + " " + fill.payout() + " for order #" + order.getId()
                        + "; the delivery of " + accepted + " item(s) was recorded.");
            }
            String item = itemName(order.getTemplate());
            send(player, "orders.delivered", "amount", Numbers.grouped(accepted), "item", item,
                    "money", Numbers.money(fill.payout()), "owner", order.getOwnerName());
            Player owner = Bukkit.getPlayer(order.getOwner());
            if (owner != null && plugin.getPlayerSettings().is(owner, Setting.ORDER_NOTIFICATIONS)) {
                send(owner, "orders.delivery-notification", "player", player.getName(), "amount", Numbers.grouped(accepted),
                        "item", item, "delivered", Numbers.grouped(order.getDelivered()), "total", Numbers.grouped(order.getAmount()));
            }
        });
    }

    // ---- collecting ------------------------------------------------------------------------------

    /** Hands the owner as many delivered items as fit in their inventory. */
    public void collect(Player player, Order order, Runnable after) {
        ItemStack template = order.getTemplate();
        int room = room(player, template);
        int taken;
        CompletableFuture<Integer> saved = null;
        synchronized (order) {
            taken = order.take(room);
            if (taken > 0) {
                saved = persist(order);
            }
        }
        if (taken == 0) {
            send(player, order.uncollected() > 0 ? "orders.inventory-full" : "orders.nothing-to-collect");
            return;
        }
        saved.whenComplete((rows, error) -> {
            if (error != null) {
                synchronized (order) {
                    order.untake(taken);
                    persist(order);
                }
                send(player, "orders.failed");
                return;
            }
            TaskManager.runTask(player, () -> {
                if (!player.isOnline()) {
                    synchronized (order) {
                        order.untake(taken);
                        persist(order);
                    }
                    return;
                }
                give(player, copies(template, taken));
                send(player, "orders.collected", "amount", Numbers.grouped(taken), "item", itemName(template));
                after.run();
            });
        });
    }

    // ---- cancelling and expiring -----------------------------------------------------------------

    /** Closes an active order and refunds the money it still holds to its owner. */
    public void cancel(CommandSender actor, Order order, Runnable after) {
        close(order, OrderStatus.CANCELLED, refund -> {
            send(actor, "orders.cancelled", "money", Numbers.money(refund));
            after.run();
        }, () -> send(actor, "orders.not-active"));
    }

    private void expireDue() {
        long now = System.currentTimeMillis();
        for (Order order : orders.values()) {
            if (order.getStatus() == OrderStatus.ACTIVE && now >= order.getExpiresAt()) {
                close(order, OrderStatus.EXPIRED, refund -> {
                    Player owner = Bukkit.getPlayer(order.getOwner());
                    if (owner != null) {
                        send(owner, "orders.expired", "item", itemName(order.getTemplate()), "money", Numbers.money(refund));
                    }
                }, () -> {
                });
            }
        }
    }

    private void close(Order order, OrderStatus as, java.util.function.DoubleConsumer refunded, Runnable notActive) {
        double refund;
        CompletableFuture<Integer> saved;
        synchronized (order) {
            refund = order.close(as);
            if (refund < 0.0D) {
                notActive.run();
                return;
            }
            saved = persist(order);
        }
        saved.whenComplete((rows, error) -> {
            if (error != null) {
                synchronized (order) {
                    order.reopen(refund);
                    persist(order);
                }
                return;
            }
            OfflinePlayer owner = Bukkit.getOfflinePlayer(order.getOwner());
            if (refund > 0.0D && !plugin.getEconomy().deposit(owner, refund)) {
                plugin.logSevere("Could not refund " + refund + " to " + order.getOwnerName() + " for order #" + order.getId() + ".");
            }
            refunded.accept(refund);
        });
    }

    /**
     * Cancels a player's active orders the same way {@link #cancel} does (used by {@code /wipe}):
     * the money they still hold goes back to the player, and delivered items stay collectable.
     */
    public void wipe(UUID uuid) {
        for (Order order : ownedBy(uuid)) {
            close(order, OrderStatus.CANCELLED, refund -> {
            }, () -> {
            });
        }
    }

    // ---- items ----------------------------------------------------------------------------------

    public static String itemName(ItemStack item) {
        return Text.strip(Compat.displayName(item));
    }

    /** {@code count} copies of {@code template}, split into full stacks. */
    static List<ItemStack> copies(ItemStack template, int count) {
        List<ItemStack> out = new ArrayList<>();
        int max = Math.max(1, template.getMaxStackSize());
        while (count > 0) {
            int size = Math.min(max, count);
            out.add(Compat.asQuantity(template, size));
            count -= size;
        }
        return out;
    }

    /** How many of {@code template} fit in the player's storage slots. */
    private static int room(Player player, ItemStack template) {
        int max = Math.max(1, template.getMaxStackSize());
        int room = 0;
        for (ItemStack slot : player.getInventory().getStorageContents()) {
            if (slot == null || Compat.isEmpty(slot)) {
                room += max;
            } else if (slot.isSimilar(template)) {
                room += Math.max(0, max - slot.getAmount());
            }
        }
        return room;
    }

    /** Gives items to an online player, dropping what does not fit at their feet. */
    private static void give(Player player, List<ItemStack> items) {
        if (items.isEmpty()) {
            return;
        }
        Map<Integer, ItemStack> leftover = player.getInventory().addItem(items.toArray(new ItemStack[0]));
        leftover.values().forEach(item -> player.getWorld().dropItemNaturally(player.getLocation(), item));
    }

    /** Returns items from a background callback; logs them for staff when the player has left. */
    private void returnLater(Player player, List<ItemStack> items) {
        if (!player.isOnline()) {
            plugin.logSevere("Could not return " + items.size() + " stack(s) to " + player.getName()
                    + " after a failed order delivery; restore them with this item data: " + ItemCodec.encode(items));
            return;
        }
        TaskManager.runTask(player, () -> give(player, items));
    }

    private void send(CommandSender to, String path, Object... placeholders) {
        plugin.getMessages().send(to, path, placeholders);
    }

    /** The chest a player puts items into to deliver them to one order. */
    static final class DeliveryChest implements InventoryHolder {
        private final Order order;
        @Getter
        private final Inventory inventory;

        DeliveryChest(Order order, String title) {
            this.order = order;
            this.inventory = Bukkit.createInventory(this, DELIVERY_SLOTS, Text.legacy(title));
        }
    }
}
