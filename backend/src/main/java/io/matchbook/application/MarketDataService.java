package io.matchbook.application;

import io.matchbook.domain.EngineEvent;
import io.matchbook.domain.Trade;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * Aggregates the raw trade stream into the views the UI needs: a bounded
 * trade tape, OHLCV candles and session ticker stats per symbol.
 *
 * <p>Writes arrive on each symbol's engine thread and reads come from HTTP
 * threads, so per-symbol state is guarded by its own monitor. Contention is
 * negligible: one writer per symbol, and reads are snapshot copies.
 */
@Service
public class MarketDataService implements EngineEventListener {

    public static final long CANDLE_INTERVAL_MS = 5_000;
    private static final int MAX_TRADES = 80;
    private static final int MAX_CANDLES = 240;

    private final Map<String, SymbolMarketData> bySymbol = new LinkedHashMap<>();

    public MarketDataService(ExchangeProperties properties) {
        for (ExchangeProperties.Instrument instrument : properties.instruments()) {
            bySymbol.put(instrument.symbol(),
                    new SymbolMarketData(Ticker.empty(instrument.symbol(), instrument.referenceTicks())));
        }
    }

    @Override
    public void onEvent(EngineEvent event) {
        if (event instanceof EngineEvent.TradeExecuted(Trade trade)) {
            data(trade.symbol()).onTrade(trade);
        }
    }

    public List<Trade> recentTrades(String symbol) {
        return data(symbol).recentTrades();
    }

    public List<Candle> candles(String symbol) {
        return data(symbol).candles();
    }

    public Ticker ticker(String symbol) {
        return data(symbol).ticker();
    }

    private SymbolMarketData data(String symbol) {
        SymbolMarketData data = bySymbol.get(symbol);
        if (data == null) {
            throw new UnknownSymbolException(symbol);
        }
        return data;
    }

    private static final class SymbolMarketData {

        private final Deque<Trade> trades = new ArrayDeque<>(MAX_TRADES);
        private final NavigableMap<Long, Candle> candles = new TreeMap<>();
        private Ticker ticker;

        SymbolMarketData(Ticker initial) {
            this.ticker = initial;
        }

        synchronized void onTrade(Trade trade) {
            if (trades.size() == MAX_TRADES) {
                trades.removeLast();
            }
            trades.addFirst(trade);

            long bucket = trade.timestamp() - trade.timestamp() % CANDLE_INTERVAL_MS;
            candles.merge(bucket,
                    Candle.opening(bucket, trade.price(), trade.quantity()),
                    (existing, ignored) -> existing.apply(trade.price(), trade.quantity()));
            if (candles.size() > MAX_CANDLES) {
                candles.pollFirstEntry();
            }

            ticker = ticker.apply(trade.price(), trade.quantity());
        }

        synchronized List<Trade> recentTrades() {
            return List.copyOf(trades);
        }

        synchronized List<Candle> candles() {
            return new ArrayList<>(candles.values());
        }

        synchronized Ticker ticker() {
            return ticker;
        }
    }
}
