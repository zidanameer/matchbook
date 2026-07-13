package io.matchbook.adapters.dto;

import io.matchbook.application.Prices;
import io.matchbook.domain.OrderSnapshot;
import io.matchbook.domain.OrderStatus;
import io.matchbook.domain.OrderType;
import io.matchbook.domain.Side;

import java.math.BigDecimal;

public record OrderDto(
        long id,
        String symbol,
        Side side,
        OrderType type,
        BigDecimal price,
        long quantity,
        long remaining,
        long filled,
        OrderStatus status,
        long timestamp) {

    public static OrderDto from(OrderSnapshot order) {
        return new OrderDto(
                order.id(),
                order.symbol(),
                order.side(),
                order.type(),
                order.type() == OrderType.MARKET ? null : Prices.toDecimal(order.price()),
                order.quantity(),
                order.remaining(),
                order.filled(),
                order.status(),
                order.timestamp());
    }
}
