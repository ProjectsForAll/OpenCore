package gg.drak.opendonut.orders;

/**
 * An order's state. Only {@link #ACTIVE} orders take deliveries; the others stay listed
 * for their owner until every delivered item has been collected.
 */
public enum OrderStatus {
    ACTIVE,
    COMPLETED,
    CANCELLED,
    EXPIRED
}
