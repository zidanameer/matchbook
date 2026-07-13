package io.matchbook.adapters.dto;

import io.matchbook.application.Prices;
import io.matchbook.application.Ticker;

import java.math.BigDecimal;

public record TickerDto(String symbol, BigDecimal lastPrice, BigDecimal openPrice,
                        BigDecimal highPrice, BigDecimal lowPrice, long volume, long tradeCount) {

    public static TickerDto from(Ticker ticker) {
        return new TickerDto(
                ticker.symbol(),
                Prices.toDecimal(ticker.lastPrice()),
                Prices.toDecimal(ticker.openPrice()),
                Prices.toDecimal(ticker.highPrice()),
                Prices.toDecimal(ticker.lowPrice()),
                ticker.volume(),
                ticker.tradeCount());
    }
}
