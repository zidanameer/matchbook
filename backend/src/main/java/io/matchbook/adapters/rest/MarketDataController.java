package io.matchbook.adapters.rest;

import io.matchbook.adapters.dto.CandleDto;
import io.matchbook.adapters.dto.DepthDto;
import io.matchbook.adapters.dto.InstrumentDto;
import io.matchbook.adapters.dto.TickerDto;
import io.matchbook.adapters.dto.TradeDto;
import io.matchbook.application.ExchangeService;
import io.matchbook.application.MarketDataService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class MarketDataController {

    private final ExchangeService exchange;
    private final MarketDataService marketData;

    public MarketDataController(ExchangeService exchange, MarketDataService marketData) {
        this.exchange = exchange;
        this.marketData = marketData;
    }

    @GetMapping("/instruments")
    public List<InstrumentDto> instruments() {
        return exchange.instruments().stream().map(InstrumentDto::from).toList();
    }

    @GetMapping("/depth/{symbol}")
    public DepthDto depth(@PathVariable String symbol,
                          @RequestParam(defaultValue = "12") int levels) {
        return DepthDto.from(exchange.depth(symbol, Math.clamp(levels, 1, 50)));
    }

    @GetMapping("/trades/{symbol}")
    public List<TradeDto> trades(@PathVariable String symbol) {
        return marketData.recentTrades(symbol).stream().map(TradeDto::from).toList();
    }

    @GetMapping("/candles/{symbol}")
    public List<CandleDto> candles(@PathVariable String symbol) {
        return marketData.candles(symbol).stream().map(CandleDto::from).toList();
    }

    @GetMapping("/ticker/{symbol}")
    public TickerDto ticker(@PathVariable String symbol) {
        return TickerDto.from(marketData.ticker(symbol));
    }
}
