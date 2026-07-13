package io.matchbook.application;

import io.matchbook.domain.DepthSnapshot;
import io.matchbook.domain.EngineEvent;
import io.matchbook.domain.OrderSnapshot;
import io.matchbook.domain.OrderType;
import io.matchbook.domain.Side;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Facade over all per-symbol engines. Commands are routed to the engine that
 * owns the symbol; every engine runs on its own thread, so different symbols
 * match in parallel while each individual book stays strictly serialised.
 */
@Service
public class ExchangeService implements DisposableBean {

    private static final long COMMAND_TIMEOUT_SECONDS = 5;

    private final ExchangeProperties properties;
    private final Map<String, SymbolEngine> engines = new LinkedHashMap<>();

    public ExchangeService(ExchangeProperties properties, List<EngineEventListener> listeners) {
        this.properties = properties;
        for (ExchangeProperties.Instrument instrument : properties.instruments()) {
            engines.put(instrument.symbol(),
                    new SymbolEngine(instrument.symbol(), event -> publish(listeners, event)));
        }
    }

    private void publish(List<EngineEventListener> listeners, EngineEvent event) {
        for (EngineEventListener listener : listeners) {
            listener.onEvent(event);
        }
    }

    public List<ExchangeProperties.Instrument> instruments() {
        return properties.instruments();
    }

    /**
     * Places an order and returns the taker's final state after matching.
     *
     * @throws OrderRejectedException if the order failed validation
     */
    public OrderSnapshot placeOrder(String symbol, Side side, OrderType type, long priceTicks, long quantity) {
        List<EngineEvent> events = await(engineFor(symbol).submit(side, type, priceTicks, quantity));
        OrderSnapshot result = null;
        for (EngineEvent event : events) {
            OrderSnapshot update = switch (event) {
                case EngineEvent.OrderRejected rejected -> throw new OrderRejectedException(rejected.reason());
                case EngineEvent.OrderAccepted accepted -> accepted.order();
                case EngineEvent.OrderUpdated updated -> updated.order();
                case EngineEvent.OrderCancelled cancelled -> cancelled.order();
                case EngineEvent.TradeExecuted ignored -> null;
            };
            if (update != null && (result == null || update.id() == result.id())) {
                result = update;
            }
        }
        return result;
    }

    /** Cancels a resting order; returns {@code false} if it was not on the book. */
    public boolean cancelOrder(String symbol, long orderId) {
        return !await(engineFor(symbol).cancel(orderId)).isEmpty();
    }

    public DepthSnapshot depth(String symbol, int levels) {
        return await(engineFor(symbol).depth(levels));
    }

    private SymbolEngine engineFor(String symbol) {
        SymbolEngine engine = engines.get(symbol);
        if (engine == null) {
            throw new UnknownSymbolException(symbol);
        }
        return engine;
    }

    private <T> T await(java.util.concurrent.CompletableFuture<T> future) {
        return future.orTimeout(COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS).join();
    }

    @Override
    public void destroy() {
        engines.values().forEach(SymbolEngine::close);
    }
}
