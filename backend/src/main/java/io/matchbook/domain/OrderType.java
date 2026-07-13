package io.matchbook.domain;

public enum OrderType {
    /** Rests on the book at its limit price if not immediately matched. */
    LIMIT,
    /** Executes against the best available prices; any unfilled remainder is cancelled. */
    MARKET
}
