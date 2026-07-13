package io.matchbook.application;

/** One OHLCV bucket of trade activity. Prices in ticks, {@code openTime} in epoch millis. */
public record Candle(long openTime, long open, long high, long low, long close, long volume) {

    public static Candle opening(long openTime, long price, long volume) {
        return new Candle(openTime, price, price, price, price, volume);
    }

    public Candle apply(long price, long quantity) {
        return new Candle(openTime, open, Math.max(high, price), Math.min(low, price), price, volume + quantity);
    }
}
