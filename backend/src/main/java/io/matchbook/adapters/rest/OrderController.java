package io.matchbook.adapters.rest;

import io.matchbook.adapters.dto.OrderDto;
import io.matchbook.application.ExchangeService;
import io.matchbook.application.OrderRejectedException;
import io.matchbook.application.Prices;
import io.matchbook.domain.OrderType;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final ExchangeService exchange;

    public OrderController(ExchangeService exchange) {
        this.exchange = exchange;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderDto placeOrder(@Valid @RequestBody PlaceOrderRequest request) {
        if (request.type() == OrderType.LIMIT && request.price() == null) {
            throw new OrderRejectedException("limit orders require a price");
        }
        if (request.type() == OrderType.MARKET && request.price() != null) {
            throw new OrderRejectedException("market orders must not carry a price");
        }
        long priceTicks = request.price() == null ? 0 : Prices.toTicks(request.price());
        return OrderDto.from(exchange.placeOrder(
                request.symbol(), request.side(), request.type(), priceTicks, request.quantity()));
    }

    @DeleteMapping("/{symbol}/{orderId}")
    public ResponseEntity<Void> cancelOrder(@PathVariable String symbol, @PathVariable long orderId) {
        return exchange.cancelOrder(symbol, orderId)
                ? ResponseEntity.noContent().build()
                : ResponseEntity.notFound().build();
    }
}
