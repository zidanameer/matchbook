package io.matchbook;

import io.matchbook.adapters.dto.DepthDto;
import io.matchbook.adapters.dto.OrderDto;
import io.matchbook.adapters.dto.TradeDto;
import io.matchbook.adapters.rest.PlaceOrderRequest;
import io.matchbook.domain.OrderStatus;
import io.matchbook.domain.OrderType;
import io.matchbook.domain.Side;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "matchbook.simulation.enabled=false")
class ExchangeApiIntegrationTest {

    @Autowired
    private TestRestTemplate rest;

    @Test
    void fullOrderLifecycleOverHttp() {
        // Rest a sell, cross it with a buy, and confirm both the fill and the tape.
        OrderDto ask = place(new PlaceOrderRequest("ACME", Side.SELL, OrderType.LIMIT, new BigDecimal("150.25"), 100));
        assertThat(ask.status()).isEqualTo(OrderStatus.NEW);

        OrderDto bid = place(new PlaceOrderRequest("ACME", Side.BUY, OrderType.LIMIT, new BigDecimal("150.30"), 40));
        assertThat(bid.status()).isEqualTo(OrderStatus.FILLED);
        assertThat(bid.filled()).isEqualTo(40);

        TradeDto[] trades = rest.getForObject("/api/trades/ACME", TradeDto[].class);
        assertThat(trades).isNotEmpty();
        assertThat(trades[0].price()).isEqualByComparingTo(new BigDecimal("150.25"));
        assertThat(trades[0].quantity()).isEqualTo(40);

        DepthDto depth = rest.getForObject("/api/depth/ACME", DepthDto.class);
        assertThat(depth.asks().getFirst().quantity()).isEqualTo(60);

        // Cancel the remainder and verify it leaves the book.
        ResponseEntity<Void> cancelled = rest.exchange(
                org.springframework.http.RequestEntity.delete("/api/orders/ACME/" + ask.id()).build(), Void.class);
        assertThat(cancelled.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        ResponseEntity<Void> cancelledAgain = rest.exchange(
                org.springframework.http.RequestEntity.delete("/api/orders/ACME/" + ask.id()).build(), Void.class);
        assertThat(cancelledAgain.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void rejectsInvalidRequests() {
        ResponseEntity<String> unknownSymbol = rest.postForEntity("/api/orders",
                new PlaceOrderRequest("NOPE", Side.BUY, OrderType.LIMIT, BigDecimal.ONE, 10), String.class);
        assertThat(unknownSymbol.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        ResponseEntity<String> priceless = rest.postForEntity("/api/orders",
                new PlaceOrderRequest("ACME", Side.BUY, OrderType.LIMIT, null, 10), String.class);
        assertThat(priceless.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

        ResponseEntity<String> pricedMarket = rest.postForEntity("/api/orders",
                new PlaceOrderRequest("ACME", Side.BUY, OrderType.MARKET, BigDecimal.TEN, 10), String.class);
        assertThat(pricedMarket.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

        ResponseEntity<String> zeroQuantity = rest.postForEntity("/api/orders",
                new PlaceOrderRequest("ACME", Side.BUY, OrderType.LIMIT, BigDecimal.TEN, 0), String.class);
        assertThat(zeroQuantity.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private OrderDto place(PlaceOrderRequest request) {
        ResponseEntity<OrderDto> response = rest.postForEntity("/api/orders", request, OrderDto.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody();
    }
}
