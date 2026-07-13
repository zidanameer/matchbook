package io.matchbook.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.function.LongSupplier;

/**
 * A central limit order book for one symbol, matching with price-time priority:
 * better-priced orders trade first, and orders at the same price trade in
 * arrival order. Executions print at the resting order's price.
 *
 * <p>This class is deliberately single-threaded and framework-free. Thread
 * confinement is enforced one level up by the engine that owns the book,
 * which serialises all commands onto a dedicated thread (single-writer
 * principle) — so the matching logic itself needs no locks.
 */
public final class OrderBook {

    private final String symbol;
    private final LongSupplier clock;

    /** Bids sorted best-first (highest price), asks best-first (lowest price). */
    private final NavigableMap<Long, PriceLevel> bids = new TreeMap<>(Comparator.reverseOrder());
    private final NavigableMap<Long, PriceLevel> asks = new TreeMap<>();
    private final Map<Long, Order> restingById = new HashMap<>();

    private long nextOrderId = 1;
    private long nextTradeId = 1;

    public OrderBook(String symbol, LongSupplier clock) {
        this.symbol = symbol;
        this.clock = clock;
    }

    public OrderBook(String symbol) {
        this(symbol, System::currentTimeMillis);
    }

    /**
     * Submits an order, matching it as far as possible and resting any limit
     * remainder. Returns the resulting events in the exact order they occurred.
     */
    public List<EngineEvent> submit(Side side, OrderType type, long price, long quantity) {
        List<EngineEvent> events = new ArrayList<>();
        Order order;
        try {
            order = new Order(nextOrderId, symbol, side, type, price, quantity, clock.getAsLong());
        } catch (IllegalArgumentException e) {
            events.add(new EngineEvent.OrderRejected(symbol, e.getMessage()));
            return events;
        }
        nextOrderId++;
        events.add(new EngineEvent.OrderAccepted(order.snapshot()));

        match(order, events);

        if (order.remaining() > 0) {
            if (order.type() == OrderType.LIMIT) {
                rest(order);
            } else {
                // A market order never rests: cancel whatever the book could not fill.
                order.cancel();
                events.add(new EngineEvent.OrderCancelled(order.snapshot()));
            }
        }
        return events;
    }

    /** Cancels a resting order. Returns an empty list if it is unknown or already done. */
    public List<EngineEvent> cancel(long orderId) {
        Order order = restingById.remove(orderId);
        if (order == null) {
            return List.of();
        }
        NavigableMap<Long, PriceLevel> book = bookFor(order.side());
        PriceLevel level = book.get(order.price());
        level.remove(order);
        if (level.isEmpty()) {
            book.remove(order.price());
        }
        order.cancel();
        return List.of(new EngineEvent.OrderCancelled(order.snapshot()));
    }

    private void match(Order taker, List<EngineEvent> events) {
        NavigableMap<Long, PriceLevel> opposite = bookFor(taker.side().opposite());

        while (taker.remaining() > 0 && !opposite.isEmpty()) {
            PriceLevel best = opposite.firstEntry().getValue();
            if (taker.type() == OrderType.LIMIT && !crosses(taker, best.price())) {
                break;
            }
            while (taker.remaining() > 0 && !best.isEmpty()) {
                Order maker = best.first();
                long qty = Math.min(taker.remaining(), maker.remaining());
                maker.fill(qty);
                taker.fill(qty);
                best.reduce(maker, qty);
                if (maker.status() == OrderStatus.FILLED) {
                    restingById.remove(maker.id());
                }

                long buyId = taker.side() == Side.BUY ? taker.id() : maker.id();
                long sellId = taker.side() == Side.SELL ? taker.id() : maker.id();
                Trade trade = new Trade(nextTradeId++, symbol, best.price(), qty,
                        buyId, sellId, taker.side(), clock.getAsLong());
                events.add(new EngineEvent.TradeExecuted(trade));
                events.add(new EngineEvent.OrderUpdated(maker.snapshot()));
                events.add(new EngineEvent.OrderUpdated(taker.snapshot()));
            }
            if (best.isEmpty()) {
                opposite.remove(best.price());
            }
        }
    }

    private boolean crosses(Order taker, long restingPrice) {
        return taker.side() == Side.BUY
                ? taker.price() >= restingPrice
                : taker.price() <= restingPrice;
    }

    private void rest(Order order) {
        bookFor(order.side())
                .computeIfAbsent(order.price(), PriceLevel::new)
                .add(order);
        restingById.put(order.id(), order);
    }

    private NavigableMap<Long, PriceLevel> bookFor(Side side) {
        return side == Side.BUY ? bids : asks;
    }

    public DepthSnapshot depth(int maxLevels) {
        return new DepthSnapshot(symbol, topLevels(bids, maxLevels), topLevels(asks, maxLevels), clock.getAsLong());
    }

    private static List<DepthSnapshot.Level> topLevels(NavigableMap<Long, PriceLevel> book, int maxLevels) {
        List<DepthSnapshot.Level> levels = new ArrayList<>(maxLevels);
        for (PriceLevel level : book.values()) {
            if (levels.size() == maxLevels) {
                break;
            }
            levels.add(new DepthSnapshot.Level(level.price(), level.totalQuantity(), level.orderCount()));
        }
        return levels;
    }

    public OrderSnapshot findResting(long orderId) {
        Order order = restingById.get(orderId);
        return order == null ? null : order.snapshot();
    }

    public int restingOrderCount() {
        return restingById.size();
    }

    public String symbol() {
        return symbol;
    }
}
