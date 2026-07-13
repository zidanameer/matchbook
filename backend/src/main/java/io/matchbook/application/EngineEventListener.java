package io.matchbook.application;

import io.matchbook.domain.EngineEvent;

/**
 * Outbound port: anything that wants to observe the engine's event stream
 * (market data aggregation, WebSocket broadcasting, persistence, ...).
 * Listeners are invoked on the engine thread of the event's symbol and must
 * therefore be fast and thread-safe.
 */
public interface EngineEventListener {

    void onEvent(EngineEvent event);
}
