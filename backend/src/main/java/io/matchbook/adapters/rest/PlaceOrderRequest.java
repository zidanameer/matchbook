package io.matchbook.adapters.rest;

import io.matchbook.domain.OrderType;
import io.matchbook.domain.Side;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record PlaceOrderRequest(
        @NotBlank String symbol,
        @NotNull Side side,
        @NotNull OrderType type,
        @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal price,
        @Min(1) @Max(1_000_000) long quantity) {
}
