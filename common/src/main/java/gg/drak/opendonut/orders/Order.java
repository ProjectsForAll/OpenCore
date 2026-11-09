package gg.drak.opendonut.orders;

import gg.drak.opendonut.util.Compat;
import java.util.UUID;
import lombok.Getter;
import org.bukkit.inventory.ItemStack;

/**
 * One buy order: its owner wants {@code amount} of {@code template} at {@code priceEach}.
 *
 * <p>The whole price is taken from the owner up front and held as {@code escrow}. Each
 * delivery moves its share of the escrow to the deliverer and adds to {@code delivered};
 * cancelling or expiring hands the rest back to the owner. Delivered items are not stored
 * as stacks: only exact matches of the template (ignoring amount) are accepted, so
 * {@code delivered - collected} copies of the template are exactly what the owner can
 * still collect.
 *
 * <p>Every state change is synchronized on the order and the module queues the matching
 * database write while still holding that lock, so writes reach the database in the same
 * order as the changes. A delivery racing an expiry or a cancel is decided by whichever
 * takes the lock first; the other sees the new state.
 */
@Getter
public final class Order {
    private final long id;
    private final UUID owner;
    private final String ownerName;
    private final ItemStack template;
    private final int amount;
    private final double priceEach;
    private final long createdAt;
    private final long expiresAt;
    private final OrderCategory category;
    private int delivered;
    private int collected;
    private double escrow;
    private OrderStatus status;

    public Order(long id, UUID owner, String ownerName, ItemStack template, int amount, double priceEach, long createdAt,
                 long expiresAt, int delivered, int collected, double escrow, OrderStatus status) {
        this.id = id;
        this.owner = owner;
        this.ownerName = ownerName;
        this.template = Compat.asOne(template);
        this.amount = amount;
        this.priceEach = priceEach;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.category = OrderCategory.of(template.getType());
        this.delivered = delivered;
        this.collected = collected;
        this.escrow = escrow;
        this.status = status;
    }

    public ItemStack getTemplate() {
        return template.clone();
    }

    public synchronized int getDelivered() {
        return delivered;
    }

    public synchronized int getCollected() {
        return collected;
    }

    public synchronized double getEscrow() {
        return escrow;
    }

    public synchronized OrderStatus getStatus() {
        return status;
    }

    /** Whether deliveries are still accepted at {@code now}. */
    public synchronized boolean isOpen(long now) {
        return status == OrderStatus.ACTIVE && now < expiresAt && delivered < amount;
    }

    public synchronized int remaining() {
        return amount - delivered;
    }

    public synchronized int uncollected() {
        return delivered - collected;
    }

    /** Money paid out to deliverers so far. */
    public synchronized double paid() {
        return delivered * priceEach;
    }

    /** Whether nothing is left to deliver, refund or collect, so the row can go. */
    public synchronized boolean isSpent() {
        return status != OrderStatus.ACTIVE && collected >= delivered;
    }

    /** Whether {@code item} (any amount) can be delivered to this order. */
    public boolean matches(ItemStack item) {
        return item != null && !Compat.isEmpty(item) && template.isSimilar(item);
    }

    // ---- state changes: callers hold the order's lock --------------------------------------

    /**
     * Accepts up to {@code offered} items. The last delivery takes whatever escrow is left,
     * so rounding never strands or overdraws money.
     *
     * @return what was accepted and paid, or null when the order is closed
     */
    Fill fill(int offered, long now) {
        if (offered <= 0 || !isOpen(now)) {
            return null;
        }
        int accepted = Math.min(offered, amount - delivered);
        OrderStatus before = status;
        delivered += accepted;
        double payout = delivered >= amount ? escrow : Math.min(escrow, roundCents(accepted * priceEach));
        escrow -= payout;
        if (delivered >= amount) {
            status = OrderStatus.COMPLETED;
            escrow = 0.0D;
        }
        return new Fill(accepted, payout, before);
    }

    void undo(Fill fill) {
        delivered -= fill.accepted();
        escrow += fill.payout();
        status = fill.statusBefore();
    }

    /**
     * Closes an active order as {@code closedAs}.
     *
     * @return the escrow to refund, or -1 when the order was not active
     */
    double close(OrderStatus closedAs) {
        if (status != OrderStatus.ACTIVE) {
            return -1.0D;
        }
        double refund = escrow;
        status = closedAs;
        escrow = 0.0D;
        return refund;
    }

    void reopen(double refund) {
        status = OrderStatus.ACTIVE;
        escrow = refund;
    }

    /** Marks up to {@code max} delivered items as collected; returns how many. */
    int take(int max) {
        int taken = Math.max(0, Math.min(max, delivered - collected));
        collected += taken;
        return taken;
    }

    void untake(int taken) {
        collected -= taken;
    }

    private static double roundCents(double value) {
        return Math.round(value * 100.0D) / 100.0D;
    }

    /** One accepted delivery: how many items, the money they earned, and the status before. */
    record Fill(int accepted, double payout, OrderStatus statusBefore) {
    }
}
