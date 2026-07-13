package io.matchbook.domain;

/**
 * An execution between two orders. Trades always print at the resting order's
 * price, so an aggressive order crossing the spread receives price improvement.
 */
public record Trade(
        long id,
        String symbol,
        long price,
        long quantity,
        long buyOrderId,
        long sellOrderId,
        Side aggressorSide,
        long timestamp) {
}
