package io.matchbook.domain;

import java.util.LinkedHashMap;
import java.util.SequencedMap;

/**
 * All resting orders at one price, in strict time priority. Backed by a
 * {@link LinkedHashMap} so the head of the FIFO queue and removal by id
 * (cancels) are both O(1).
 */
final class PriceLevel {

    private final long price;
    private final SequencedMap<Long, Order> orders = new LinkedHashMap<>();
    private long totalQuantity;

    PriceLevel(long price) {
        this.price = price;
    }

    void add(Order order) {
        orders.putLast(order.id(), order);
        totalQuantity += order.remaining();
    }

    Order first() {
        return orders.firstEntry().getValue();
    }

    /** Called after {@code first()} has been filled by {@code qty}. */
    void reduce(Order order, long qty) {
        totalQuantity -= qty;
        if (order.remaining() == 0) {
            orders.remove(order.id());
        }
    }

    boolean remove(Order order) {
        if (orders.remove(order.id()) == null) {
            return false;
        }
        totalQuantity -= order.remaining();
        return true;
    }

    boolean isEmpty() {
        return orders.isEmpty();
    }

    long price() {
        return price;
    }

    long totalQuantity() {
        return totalQuantity;
    }

    int orderCount() {
        return orders.size();
    }
}
