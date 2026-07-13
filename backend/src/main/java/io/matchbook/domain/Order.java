package io.matchbook.domain;

import java.util.Objects;

/**
 * A single order in the book. Prices are integer ticks (1 tick = $0.01) and
 * quantities are whole units — the matching core never touches floating point.
 *
 * <p>Instances are mutated only by {@link OrderBook} on its owning engine
 * thread; everything that leaves the engine is an immutable {@link OrderSnapshot}.
 */
public final class Order {

    private final long id;
    private final String symbol;
    private final Side side;
    private final OrderType type;
    private final long price;
    private final long quantity;
    private final long timestamp;

    private long remaining;
    private OrderStatus status;

    Order(long id, String symbol, Side side, OrderType type, long price, long quantity, long timestamp) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        if (type == OrderType.LIMIT && price <= 0) {
            throw new IllegalArgumentException("limit price must be positive");
        }
        this.id = id;
        this.symbol = Objects.requireNonNull(symbol, "symbol");
        this.side = Objects.requireNonNull(side, "side");
        this.type = Objects.requireNonNull(type, "type");
        this.price = price;
        this.quantity = quantity;
        this.timestamp = timestamp;
        this.remaining = quantity;
        this.status = OrderStatus.NEW;
    }

    void fill(long qty) {
        if (qty <= 0 || qty > remaining) {
            throw new IllegalStateException("invalid fill of " + qty + " against remaining " + remaining);
        }
        remaining -= qty;
        status = remaining == 0 ? OrderStatus.FILLED : OrderStatus.PARTIALLY_FILLED;
    }

    void cancel() {
        if (status.isTerminal()) {
            throw new IllegalStateException("cannot cancel order in terminal state " + status);
        }
        status = OrderStatus.CANCELLED;
    }

    public OrderSnapshot snapshot() {
        return new OrderSnapshot(id, symbol, side, type, price, quantity, remaining, status, timestamp);
    }

    public long id() {
        return id;
    }

    public String symbol() {
        return symbol;
    }

    public Side side() {
        return side;
    }

    public OrderType type() {
        return type;
    }

    public long price() {
        return price;
    }

    public long quantity() {
        return quantity;
    }

    public long remaining() {
        return remaining;
    }

    public OrderStatus status() {
        return status;
    }

    public long timestamp() {
        return timestamp;
    }
}
