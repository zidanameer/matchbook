package io.matchbook.adapters.dto;

import io.matchbook.application.Prices;
import io.matchbook.domain.DepthSnapshot;

import java.math.BigDecimal;
import java.util.List;

public record DepthDto(String symbol, List<LevelDto> bids, List<LevelDto> asks, long timestamp) {

    public record LevelDto(BigDecimal price, long quantity, int orderCount) {

        static LevelDto from(DepthSnapshot.Level level) {
            return new LevelDto(Prices.toDecimal(level.price()), level.quantity(), level.orderCount());
        }
    }

    public static DepthDto from(DepthSnapshot depth) {
        return new DepthDto(
                depth.symbol(),
                depth.bids().stream().map(LevelDto::from).toList(),
                depth.asks().stream().map(LevelDto::from).toList(),
                depth.timestamp());
    }
}
