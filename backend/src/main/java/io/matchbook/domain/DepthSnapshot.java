package io.matchbook.domain;

import java.util.List;

/** Aggregated top-of-book view: best bids and asks by price level. */
public record DepthSnapshot(String symbol, List<Level> bids, List<Level> asks, long timestamp) {

    public record Level(long price, long quantity, int orderCount) {
    }
}
