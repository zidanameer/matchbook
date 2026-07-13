package io.matchbook.adapters.ws;

import io.matchbook.adapters.dto.OrderDto;
import io.matchbook.adapters.dto.TradeDto;
import io.matchbook.application.EngineEventListener;
import io.matchbook.domain.EngineEvent;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pushes engine events out over STOMP. Trade prints and order lifecycle
 * updates are latency-sensitive, so they go out immediately from the engine
 * thread; depth/ticker/candle snapshots are merely "current state" and are
 * conflated — this class only records which symbols changed, and
 * {@link MarketDataScheduler} flushes them at a fixed cadence so a burst of
 * matching activity cannot flood every subscriber.
 */
@Component
public class MarketDataBroadcaster implements EngineEventListener {

    private final SimpMessagingTemplate messaging;
    private final Set<String> dirtySymbols = ConcurrentHashMap.newKeySet();

    public MarketDataBroadcaster(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    @Override
    public void onEvent(EngineEvent event) {
        switch (event) {
            case EngineEvent.TradeExecuted(var trade) ->
                    messaging.convertAndSend("/topic/trades." + trade.symbol(), TradeDto.from(trade));
            case EngineEvent.OrderAccepted(var order) ->
                    messaging.convertAndSend("/topic/orders." + order.symbol(), OrderDto.from(order));
            case EngineEvent.OrderUpdated(var order) ->
                    messaging.convertAndSend("/topic/orders." + order.symbol(), OrderDto.from(order));
            case EngineEvent.OrderCancelled(var order) ->
                    messaging.convertAndSend("/topic/orders." + order.symbol(), OrderDto.from(order));
            case EngineEvent.OrderRejected ignored -> {
                // Rejections are returned synchronously on the REST call; nothing to broadcast.
            }
        }
        dirtySymbols.add(event.symbol());
    }

    /** Returns the symbols whose books changed since the last drain, and resets the set. */
    Set<String> drainDirtySymbols() {
        Set<String> drained = new HashSet<>(dirtySymbols);
        dirtySymbols.removeAll(drained);
        return drained;
    }
}
