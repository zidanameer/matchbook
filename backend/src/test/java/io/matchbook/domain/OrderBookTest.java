package io.matchbook.domain;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OrderBookTest {

    private OrderBook book;
    private long fakeTime;

    @BeforeEach
    void setUp() {
        fakeTime = 1_000_000;
        book = new OrderBook("TEST", () -> fakeTime++);
    }

    private OrderSnapshot submit(Side side, OrderType type, long price, long qty) {
        List<EngineEvent> events = book.submit(side, type, price, qty);
        return lastOrderState(events, acceptedId(events));
    }

    private long acceptedId(List<EngineEvent> events) {
        return events.stream()
                .filter(EngineEvent.OrderAccepted.class::isInstance)
                .map(e -> ((EngineEvent.OrderAccepted) e).order().id())
                .findFirst()
                .orElseThrow();
    }

    private OrderSnapshot lastOrderState(List<EngineEvent> events, long orderId) {
        OrderSnapshot last = null;
        for (EngineEvent event : events) {
            OrderSnapshot snapshot = switch (event) {
                case EngineEvent.OrderAccepted(var o) -> o;
                case EngineEvent.OrderUpdated(var o) -> o;
                case EngineEvent.OrderCancelled(var o) -> o;
                default -> null;
            };
            if (snapshot != null && snapshot.id() == orderId) {
                last = snapshot;
            }
        }
        return last;
    }

    private List<Trade> trades(List<EngineEvent> events) {
        return events.stream()
                .filter(EngineEvent.TradeExecuted.class::isInstance)
                .map(e -> ((EngineEvent.TradeExecuted) e).trade())
                .toList();
    }

    @Nested
    @DisplayName("Resting and crossing")
    class RestingAndCrossing {

        @Test
        @DisplayName("a limit order with no counterparty rests on the book")
        void limitOrderRests() {
            OrderSnapshot order = submit(Side.BUY, OrderType.LIMIT, 10_000, 100);

            assertThat(order.status()).isEqualTo(OrderStatus.NEW);
            assertThat(book.findResting(order.id())).isNotNull();
            assertThat(book.depth(5).bids())
                    .containsExactly(new DepthSnapshot.Level(10_000, 100, 1));
        }

        @Test
        @DisplayName("crossing limit orders execute at the resting order's price")
        void executesAtRestingPrice() {
            submit(Side.SELL, OrderType.LIMIT, 10_050, 100);
            List<EngineEvent> events = book.submit(Side.BUY, OrderType.LIMIT, 10_100, 100);

            List<Trade> trades = trades(events);
            assertThat(trades).hasSize(1);
            assertThat(trades.getFirst().price()).isEqualTo(10_050); // price improvement for the buyer
            assertThat(trades.getFirst().quantity()).isEqualTo(100);
            assertThat(trades.getFirst().aggressorSide()).isEqualTo(Side.BUY);
        }

        @Test
        @DisplayName("non-crossing orders do not trade")
        void noTradeWhenSpreadNotCrossed() {
            submit(Side.SELL, OrderType.LIMIT, 10_100, 100);
            List<EngineEvent> events = book.submit(Side.BUY, OrderType.LIMIT, 10_000, 100);

            assertThat(trades(events)).isEmpty();
            assertThat(book.depth(5).bids()).hasSize(1);
            assertThat(book.depth(5).asks()).hasSize(1);
        }
    }

    @Nested
    @DisplayName("Price-time priority")
    class PriceTimePriority {

        @Test
        @DisplayName("better-priced orders fill first regardless of arrival order")
        void pricePriority() {
            submit(Side.SELL, OrderType.LIMIT, 10_100, 100); // arrived first, worse price
            OrderSnapshot betterAsk = submit(Side.SELL, OrderType.LIMIT, 10_050, 100);

            List<EngineEvent> events = book.submit(Side.BUY, OrderType.LIMIT, 10_200, 100);

            List<Trade> trades = trades(events);
            assertThat(trades).hasSize(1);
            assertThat(trades.getFirst().sellOrderId()).isEqualTo(betterAsk.id());
            assertThat(trades.getFirst().price()).isEqualTo(10_050);
        }

        @Test
        @DisplayName("orders at the same price fill in FIFO arrival order")
        void timePriorityWithinLevel() {
            OrderSnapshot first = submit(Side.SELL, OrderType.LIMIT, 10_000, 50);
            OrderSnapshot second = submit(Side.SELL, OrderType.LIMIT, 10_000, 50);

            List<EngineEvent> events = book.submit(Side.BUY, OrderType.LIMIT, 10_000, 75);

            List<Trade> trades = trades(events);
            assertThat(trades).hasSize(2);
            assertThat(trades.get(0).sellOrderId()).isEqualTo(first.id());
            assertThat(trades.get(0).quantity()).isEqualTo(50);
            assertThat(trades.get(1).sellOrderId()).isEqualTo(second.id());
            assertThat(trades.get(1).quantity()).isEqualTo(25);
        }

        @Test
        @DisplayName("a cancelled order loses its queue position permanently")
        void cancelForfeitsPriority() {
            OrderSnapshot first = submit(Side.SELL, OrderType.LIMIT, 10_000, 50);
            OrderSnapshot second = submit(Side.SELL, OrderType.LIMIT, 10_000, 50);
            book.cancel(first.id());

            List<EngineEvent> events = book.submit(Side.BUY, OrderType.LIMIT, 10_000, 50);

            assertThat(trades(events)).singleElement()
                    .extracting(Trade::sellOrderId)
                    .isEqualTo(second.id());
        }
    }

    @Nested
    @DisplayName("Partial fills")
    class PartialFills {

        @Test
        @DisplayName("an aggressive order larger than the resting quantity partially fills and rests")
        void takerRemainderRests() {
            submit(Side.SELL, OrderType.LIMIT, 10_000, 60);

            OrderSnapshot taker = submit(Side.BUY, OrderType.LIMIT, 10_000, 100);

            assertThat(taker.status()).isEqualTo(OrderStatus.PARTIALLY_FILLED);
            assertThat(taker.filled()).isEqualTo(60);
            assertThat(taker.remaining()).isEqualTo(40);
            assertThat(book.depth(5).bids())
                    .containsExactly(new DepthSnapshot.Level(10_000, 40, 1));
            assertThat(book.depth(5).asks()).isEmpty();
        }

        @Test
        @DisplayName("a resting order can be consumed across multiple incoming orders")
        void makerFilledIncrementally() {
            OrderSnapshot maker = submit(Side.SELL, OrderType.LIMIT, 10_000, 100);

            submit(Side.BUY, OrderType.LIMIT, 10_000, 30);
            assertThat(book.findResting(maker.id()).remaining()).isEqualTo(70);

            submit(Side.BUY, OrderType.LIMIT, 10_000, 70);
            assertThat(book.findResting(maker.id())).isNull();
            assertThat(book.depth(5).asks()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Market orders")
    class MarketOrders {

        @Test
        @DisplayName("a market order sweeps multiple price levels")
        void sweepsLevels() {
            submit(Side.SELL, OrderType.LIMIT, 10_000, 50);
            submit(Side.SELL, OrderType.LIMIT, 10_100, 50);
            submit(Side.SELL, OrderType.LIMIT, 10_200, 50);

            List<EngineEvent> events = book.submit(Side.BUY, OrderType.MARKET, 0, 120);

            List<Trade> trades = trades(events);
            assertThat(trades).extracting(Trade::price).containsExactly(10_000L, 10_100L, 10_200L);
            assertThat(trades).extracting(Trade::quantity).containsExactly(50L, 50L, 20L);
            assertThat(lastOrderState(events, acceptedId(events)).status()).isEqualTo(OrderStatus.FILLED);
        }

        @Test
        @DisplayName("an unfillable market order remainder is cancelled, never rested")
        void marketRemainderCancelled() {
            submit(Side.SELL, OrderType.LIMIT, 10_000, 50);

            OrderSnapshot taker = submit(Side.BUY, OrderType.MARKET, 0, 80);

            assertThat(taker.status()).isEqualTo(OrderStatus.CANCELLED);
            assertThat(taker.filled()).isEqualTo(50);
            assertThat(book.depth(5).bids()).isEmpty();
        }

        @Test
        @DisplayName("a market order against an empty book fills nothing")
        void marketAgainstEmptyBook() {
            OrderSnapshot taker = submit(Side.BUY, OrderType.MARKET, 0, 80);

            assertThat(taker.status()).isEqualTo(OrderStatus.CANCELLED);
            assertThat(taker.filled()).isZero();
        }
    }

    @Nested
    @DisplayName("Cancellation")
    class Cancellation {

        @Test
        @DisplayName("cancelling a resting order removes it and its empty price level")
        void cancelRemovesOrder() {
            OrderSnapshot order = submit(Side.BUY, OrderType.LIMIT, 10_000, 100);

            List<EngineEvent> events = book.cancel(order.id());

            assertThat(events).singleElement().isInstanceOf(EngineEvent.OrderCancelled.class);
            assertThat(book.findResting(order.id())).isNull();
            assertThat(book.depth(5).bids()).isEmpty();
        }

        @Test
        @DisplayName("cancelling an unknown or already-filled order is a no-op")
        void cancelUnknownOrder() {
            submit(Side.SELL, OrderType.LIMIT, 10_000, 50);
            OrderSnapshot filled = submit(Side.BUY, OrderType.LIMIT, 10_000, 50);

            assertThat(book.cancel(9_999)).isEmpty();
            assertThat(book.cancel(filled.id())).isEmpty();
        }

        @Test
        @DisplayName("cancelling one order leaves the rest of its price level intact")
        void cancelLeavesLevelIntact() {
            OrderSnapshot a = submit(Side.BUY, OrderType.LIMIT, 10_000, 100);
            submit(Side.BUY, OrderType.LIMIT, 10_000, 40);

            book.cancel(a.id());

            assertThat(book.depth(5).bids())
                    .containsExactly(new DepthSnapshot.Level(10_000, 40, 1));
        }
    }

    @Nested
    @DisplayName("Validation and depth")
    class ValidationAndDepth {

        @Test
        @DisplayName("non-positive quantities and prices are rejected")
        void rejectsInvalidOrders() {
            assertThat(book.submit(Side.BUY, OrderType.LIMIT, 10_000, 0))
                    .singleElement().isInstanceOf(EngineEvent.OrderRejected.class);
            assertThat(book.submit(Side.BUY, OrderType.LIMIT, 0, 100))
                    .singleElement().isInstanceOf(EngineEvent.OrderRejected.class);
        }

        @Test
        @DisplayName("depth aggregates quantity and order count per level, best price first")
        void depthAggregation() {
            submit(Side.BUY, OrderType.LIMIT, 9_900, 100);
            submit(Side.BUY, OrderType.LIMIT, 10_000, 50);
            submit(Side.BUY, OrderType.LIMIT, 10_000, 30);
            submit(Side.SELL, OrderType.LIMIT, 10_100, 70);

            DepthSnapshot depth = book.depth(5);

            assertThat(depth.bids()).containsExactly(
                    new DepthSnapshot.Level(10_000, 80, 2),
                    new DepthSnapshot.Level(9_900, 100, 1));
            assertThat(depth.asks()).containsExactly(
                    new DepthSnapshot.Level(10_100, 70, 1));
        }

        @Test
        @DisplayName("depth respects the requested maximum number of levels")
        void depthLimit() {
            for (int i = 0; i < 10; i++) {
                submit(Side.BUY, OrderType.LIMIT, 9_000 + i * 10, 10);
            }

            assertThat(book.depth(3).bids()).hasSize(3);
            assertThat(book.depth(3).bids().getFirst().price()).isEqualTo(9_090);
        }
    }
}
