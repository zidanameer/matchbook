package io.matchbook.application;

import io.matchbook.domain.DepthSnapshot;
import io.matchbook.domain.EngineEvent;
import io.matchbook.domain.OrderBook;
import io.matchbook.domain.OrderType;
import io.matchbook.domain.Side;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Owns one symbol's order book and enforces the single-writer principle:
 * every command is serialised onto a dedicated engine thread, so the book
 * itself needs no synchronisation and event order is deterministic.
 * (The same idea LMAX Disruptor-based exchanges use, without the ring buffer.)
 */
public final class SymbolEngine implements AutoCloseable {

    private final String symbol;
    private final OrderBook book;
    private final Consumer<EngineEvent> publisher;
    private final ExecutorService engineThread;

    public SymbolEngine(String symbol, Consumer<EngineEvent> publisher) {
        this.symbol = symbol;
        this.book = new OrderBook(symbol);
        this.publisher = publisher;
        this.engineThread = Executors.newSingleThreadExecutor(
                r -> new Thread(r, "engine-" + symbol.toLowerCase()));
    }

    public CompletableFuture<List<EngineEvent>> submit(Side side, OrderType type, long price, long quantity) {
        return execute(() -> book.submit(side, type, price, quantity));
    }

    public CompletableFuture<List<EngineEvent>> cancel(long orderId) {
        return execute(() -> book.cancel(orderId));
    }

    public CompletableFuture<DepthSnapshot> depth(int levels) {
        return CompletableFuture.supplyAsync(() -> book.depth(levels), engineThread);
    }

    private CompletableFuture<List<EngineEvent>> execute(Supplier<List<EngineEvent>> command) {
        return CompletableFuture.supplyAsync(() -> {
            List<EngineEvent> events = command.get();
            events.forEach(publisher);
            return events;
        }, engineThread);
    }

    public String symbol() {
        return symbol;
    }

    @Override
    public void close() {
        engineThread.shutdown();
        try {
            if (!engineThread.awaitTermination(2, TimeUnit.SECONDS)) {
                engineThread.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            engineThread.shutdownNow();
        }
    }
}
