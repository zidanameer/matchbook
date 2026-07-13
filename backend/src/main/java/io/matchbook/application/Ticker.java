package io.matchbook.application;

/** Session statistics for one symbol. Prices in ticks. */
public record Ticker(String symbol, long lastPrice, long openPrice, long highPrice,
                     long lowPrice, long volume, long tradeCount) {

    public static Ticker empty(String symbol, long referencePrice) {
        return new Ticker(symbol, referencePrice, referencePrice, referencePrice, referencePrice, 0, 0);
    }

    public Ticker apply(long price, long quantity) {
        boolean first = tradeCount == 0;
        return new Ticker(symbol,
                price,
                first ? price : openPrice,
                first ? price : Math.max(highPrice, price),
                first ? price : Math.min(lowPrice, price),
                volume + quantity,
                tradeCount + 1);
    }
}
