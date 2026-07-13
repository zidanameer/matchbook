package io.matchbook.adapters.ws;

import io.matchbook.adapters.dto.CandleDto;
import io.matchbook.adapters.dto.DepthDto;
import io.matchbook.adapters.dto.TickerDto;
import io.matchbook.application.Candle;
import io.matchbook.application.ExchangeService;
import io.matchbook.application.MarketDataService;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Flushes conflated market-data snapshots (depth, ticker, latest candle) for
 * every symbol whose book changed since the previous tick. See
 * {@link MarketDataBroadcaster} for why these are not sent per-event.
 */
@Component
public class MarketDataScheduler {

    static final int BROADCAST_DEPTH_LEVELS = 12;

    private final MarketDataBroadcaster broadcaster;
    private final ExchangeService exchange;
    private final MarketDataService marketData;
    private final SimpMessagingTemplate messaging;

    public MarketDataScheduler(MarketDataBroadcaster broadcaster, ExchangeService exchange,
                               MarketDataService marketData, SimpMessagingTemplate messaging) {
        this.broadcaster = broadcaster;
        this.exchange = exchange;
        this.marketData = marketData;
        this.messaging = messaging;
    }

    @Scheduled(fixedDelay = 250)
    public void flush() {
        for (String symbol : broadcaster.drainDirtySymbols()) {
            messaging.convertAndSend("/topic/depth." + symbol,
                    DepthDto.from(exchange.depth(symbol, BROADCAST_DEPTH_LEVELS)));
            messaging.convertAndSend("/topic/ticker." + symbol,
                    TickerDto.from(marketData.ticker(symbol)));
            List<Candle> candles = marketData.candles(symbol);
            if (!candles.isEmpty()) {
                messaging.convertAndSend("/topic/candles." + symbol,
                        CandleDto.from(candles.getLast()));
            }
        }
    }
}
