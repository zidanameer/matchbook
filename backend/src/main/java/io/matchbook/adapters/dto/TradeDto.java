package io.matchbook.adapters.dto;

import io.matchbook.application.Prices;
import io.matchbook.domain.Side;
import io.matchbook.domain.Trade;

import java.math.BigDecimal;

public record TradeDto(
        long id,
        String symbol,
        BigDecimal price,
        long quantity,
        long buyOrderId,
        long sellOrderId,
        Side aggressorSide,
        long timestamp) {

    public static TradeDto from(Trade trade) {
        return new TradeDto(
                trade.id(),
                trade.symbol(),
                Prices.toDecimal(trade.price()),
                trade.quantity(),
                trade.buyOrderId(),
                trade.sellOrderId(),
                trade.aggressorSide(),
                trade.timestamp());
    }
}
