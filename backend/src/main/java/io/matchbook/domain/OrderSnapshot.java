package io.matchbook.domain;

/** Immutable view of an order's state, safe to publish across threads. */
public record OrderSnapshot(
        long id,
        String symbol,
        Side side,
        OrderType type,
        long price,
        long quantity,
        long remaining,
        OrderStatus status,
        long timestamp) {

    public long filled() {
        return quantity - remaining;
    }
}
