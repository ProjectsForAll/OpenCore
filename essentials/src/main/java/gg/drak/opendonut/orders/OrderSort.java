package gg.drak.opendonut.orders;

import java.util.Comparator;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** How the order menu sorts; ties fall back to the newest order first. */
@RequiredArgsConstructor
public enum OrderSort {
    MOST_PAID("most-paid", Comparator.comparingDouble(Order::paid).reversed()),
    MOST_DELIVERED("most-delivered", Comparator.comparingInt(Order::getDelivered).reversed()),
    RECENTLY_LISTED("recently-listed", Comparator.comparingLong(Order::getCreatedAt).reversed()),
    MOST_MONEY_PER_ITEM("most-money-per-item", Comparator.comparingDouble(Order::getPriceEach).reversed());

    /** The key used for this sort in {@code guis/orders.yml}. */
    @Getter
    private final String key;
    private final Comparator<Order> order;

    public Comparator<Order> comparator() {
        return order.thenComparing(Comparator.comparingLong(Order::getCreatedAt).reversed());
    }

    public OrderSort next() {
        OrderSort[] all = values();
        return all[(ordinal() + 1) % all.length];
    }
}
