package io.matchbook.application;

import io.matchbook.domain.EngineEvent;
import io.matchbook.domain.OrderType;
import io.matchbook.domain.Side;
import io.matchbook.domain.Trade;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class SymbolEngineTest {

    @Test
    void submissionsFromManyThreadsAreSerialisedWithoutLosingVolume() throws Exception {
        int threads = 8;
        int ordersPerThread = 250;
        ConcurrentLinkedQueue<EngineEvent> events = new ConcurrentLinkedQueue<>();

        try (SymbolEngine engine = new SymbolEngine("TEST", events::add);
             ExecutorService pool = Executors.newFixedThreadPool(threads)) {

            CountDownLatch start = new CountDownLatch(1);
            List<CompletableFuture<?>> futures = new java.util.ArrayList<>();
            for (int t = 0; t < threads; t++) {
                Side side = t % 2 == 0 ? Side.BUY : Side.SELL;
                futures.add(CompletableFuture.runAsync(() -> {
                    try {
                        start.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    for (int i = 0; i < ordersPerThread; i++) {
                        engine.submit(side, OrderType.LIMIT, 10_000, 10).join();
                    }
                }, pool));
            }
            start.countDown();
            CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                    .get(30, TimeUnit.SECONDS);
        }

        // Equal buy and sell volume at one price: every unit must cross exactly once.
        long expectedVolume = (long) threads / 2 * ordersPerThread * 10;
        long tradedVolume = events.stream()
                .filter(EngineEvent.TradeExecuted.class::isInstance)
                .map(e -> ((EngineEvent.TradeExecuted) e).trade())
                .mapToLong(Trade::quantity)
                .sum();
        assertThat(tradedVolume).isEqualTo(expectedVolume);

        // The single-writer engine must hand every trade a unique, gap-free id.
        List<Long> tradeIds = events.stream()
                .filter(EngineEvent.TradeExecuted.class::isInstance)
                .map(e -> ((EngineEvent.TradeExecuted) e).trade().id())
                .sorted()
                .toList();
        assertThat(tradeIds).doesNotHaveDuplicates();
        assertThat(tradeIds.getLast()).isEqualTo(tradeIds.size());
    }
}
