package io.matchbook.domain;

/**
 * Everything the matching engine tells the outside world. Events are emitted
 * in deterministic order from the single engine thread that owns a symbol.
 */
public sealed interface EngineEvent {

    String symbol();

    /** A new order passed validation and entered the matching engine. */
    record OrderAccepted(OrderSnapshot order) implements EngineEvent {
        @Override
        public String symbol() {
            return order.symbol();
        }
    }

    /** An order's remaining quantity or status changed because of a fill. */
    record OrderUpdated(OrderSnapshot order) implements EngineEvent {
        @Override
        public String symbol() {
            return order.symbol();
        }
    }

    /** An order left the book without fully filling (user cancel, or unfilled market remainder). */
    record OrderCancelled(OrderSnapshot order) implements EngineEvent {
        @Override
        public String symbol() {
            return order.symbol();
        }
    }

    /** An order failed validation and never reached the book. */
    record OrderRejected(String symbol, String reason) implements EngineEvent {
    }

    /** Two orders crossed. */
    record TradeExecuted(Trade trade) implements EngineEvent {
        @Override
        public String symbol() {
            return trade.symbol();
        }
    }
}
