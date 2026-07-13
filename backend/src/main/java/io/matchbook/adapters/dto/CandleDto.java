package io.matchbook.adapters.dto;

import io.matchbook.application.Candle;
import io.matchbook.application.Prices;

import java.math.BigDecimal;

public record CandleDto(long openTime, BigDecimal open, BigDecimal high, BigDecimal low,
                        BigDecimal close, long volume) {

    public static CandleDto from(Candle candle) {
        return new CandleDto(
                candle.openTime(),
                Prices.toDecimal(candle.open()),
                Prices.toDecimal(candle.high()),
                Prices.toDecimal(candle.low()),
                Prices.toDecimal(candle.close()),
                candle.volume());
    }
}
