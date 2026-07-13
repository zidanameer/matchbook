# MatchBook — a real-time exchange matching engine

MatchBook is a miniature stock exchange, built end to end: a **central limit
order book with price-time-priority matching** in Java, streaming live market
data over WebSockets to an **Angular trading terminal** with an order-book
ladder, time & sales tape, candlestick chart and order ticket. Simulated
market makers keep the books alive, so the moment you start it you are trading
against a moving market.

This is the machinery that sits at the heart of real exchanges (NASDAQ, LSE,
Binance) — not another CRUD app.

![MatchBook terminal](docs/terminal.png)

```
Angular 19 terminal  ⇄  REST (order entry)  ⇄  Spring Boot 3 / Java 21
        ⇡  STOMP over WebSocket (market data stream)  ⇣
   depth · trades · candles · ticker · order lifecycle events
```

## What it does

- **Limit and market orders** with partial fills, cancels, and correct
  price-time priority: better prices trade first, equal prices trade FIFO,
  executions print at the resting order's price (aggressors get price
  improvement).
- **Live market data**: an aggregated depth ladder, every trade print, 5-second
  OHLCV candles and session stats, streamed over STOMP and rendered in real time.
- **Simulated market participants**: a market-maker bot quotes both sides of
  every book around a mean-reverting random walk while noise traders fire
  market orders — four instruments trade continuously out of the box.
- **A trading terminal** with click-to-prefill ladder, order blotter that
  tracks your orders' fill state live, and a hand-rolled SVG candle chart
  (no charting library).

## Architecture

Hexagonal (ports & adapters): the matching core is pure Java with zero
framework dependencies; Spring lives only at the edges.

```mermaid
flowchart LR
    subgraph Frontend["Angular 19 terminal"]
        UI[Signal store + OnPush components]
    end

    subgraph Adapters
        REST[REST controllers]
        WS[STOMP broadcaster<br/>+ conflation scheduler]
        SIM[Market-maker bot]
    end

    subgraph Application
        EX[ExchangeService]
        ENG1[SymbolEngine · thread ACME]
        ENG2[SymbolEngine · thread GLXY …]
        MD[MarketDataService<br/>tape · candles · ticker]
    end

    subgraph Domain["Domain (pure Java, no Spring)"]
        OB[OrderBook<br/>TreeMap price levels · FIFO queues]
    end

    UI -- "POST /api/orders" --> REST
    UI <-. "/topic/depth·trades·candles·ticker·orders" .- WS
    REST --> EX
    SIM --> EX
    EX --> ENG1 & ENG2
    ENG1 & ENG2 --> OB
    ENG1 & ENG2 -- "EngineEvent stream" --> MD & WS
```

### Design decisions worth reading the code for

| Decision | Where | Why |
|---|---|---|
| **Single-writer engines** — one dedicated thread owns each symbol's book; commands are serialised onto it | [`SymbolEngine`](backend/src/main/java/io/matchbook/application/SymbolEngine.java) | The matching path needs no locks, event order is deterministic, and symbols still match in parallel with each other. Same principle as LMAX-style exchanges. |
| **Integer tick prices** — the core only ever sees `long` ticks (1 tick = $0.01); decimals exist solely at the API boundary | [`Order`](backend/src/main/java/io/matchbook/domain/Order.java), [`Prices`](backend/src/main/java/io/matchbook/application/Prices.java) | Floating point has no place inside a matching engine. |
| **O(1) hot path** — `TreeMap` price levels holding `LinkedHashMap`-backed FIFO queues | [`OrderBook`](backend/src/main/java/io/matchbook/domain/OrderBook.java), [`PriceLevel`](backend/src/main/java/io/matchbook/domain/PriceLevel.java) | Best-level lookup O(log L), match against queue head O(1), cancel by id O(1). |
| **Event-sourced boundary** — the engine's only output is an ordered stream of immutable `EngineEvent`s; market data, broadcasting, and REST replies are all projections of it | [`EngineEvent`](backend/src/main/java/io/matchbook/domain/EngineEvent.java) (sealed interface + records) | One source of truth; new consumers (persistence, risk checks) plug in without touching the core. |
| **Conflated broadcasting** — trade prints and order updates go out immediately; depth/ticker/candle snapshots are flushed at a fixed 250 ms cadence, only for symbols that changed | [`MarketDataBroadcaster`](backend/src/main/java/io/matchbook/adapters/ws/MarketDataBroadcaster.java), [`MarketDataScheduler`](backend/src/main/java/io/matchbook/adapters/ws/MarketDataScheduler.java) | A burst of matching activity cannot flood every subscriber — the standard market-data conflation pattern. |
| **Signals + OnPush everywhere** — a single store exposes state as signals; components derive geometry/rows with `computed()` | [`ExchangeStore`](frontend/src/app/core/exchange-store.service.ts) | The UI re-renders exactly when data changes and never otherwise, even at market-data rates. |

## Running it

Prerequisites: **Java 21+**, **Maven 3.9+**, **Node 20+**.

```bash
# 1. Backend (port 8080)
cd backend
mvn spring-boot:run

# 2. Frontend (port 4200; proxies /api and /ws to the backend)
cd frontend
npm install
npm start
```

Open <http://localhost:4200> — the bots are already trading. Click a ladder
price to load it into the ticket, buy into the spread with a market order,
or rest a limit order below the market and watch it fill as the price walks
into it.

To drive the exchange entirely by hand, disable the simulation:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--matchbook.simulation.enabled=false
```

Instruments (symbols, names, reference prices) are configured in
[`application.yml`](backend/src/main/resources/application.yml).

## Tests

```bash
cd backend
mvn test
```

20 tests in three layers:

- [`OrderBookTest`](backend/src/test/java/io/matchbook/domain/OrderBookTest.java) —
  matching semantics: resting/crossing, price priority, FIFO time priority,
  queue-position loss on cancel, partial fills, market-order sweeps,
  unfillable remainders, depth aggregation, validation.
- [`SymbolEngineTest`](backend/src/test/java/io/matchbook/application/SymbolEngineTest.java) —
  hammers one engine from 8 threads and proves volume conservation and
  gap-free trade ids, i.e. the single-writer serialisation actually holds.
- [`ExchangeApiIntegrationTest`](backend/src/test/java/io/matchbook/ExchangeApiIntegrationTest.java) —
  full HTTP lifecycle: place → fill → tape → depth → cancel → 404, plus
  validation errors as RFC 7807 problem details.

## API

### REST

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/orders` | Place an order: `{symbol, side, type, price, quantity}` (price omitted for `MARKET`). Returns the order's state after matching. |
| `DELETE` | `/api/orders/{symbol}/{orderId}` | Cancel a resting order (204, or 404 if not on the book). |
| `GET` | `/api/instruments` | Listed instruments. |
| `GET` | `/api/depth/{symbol}?levels=12` | Aggregated order-book depth. |
| `GET` | `/api/trades/{symbol}` | Recent trade prints. |
| `GET` | `/api/candles/{symbol}` | 5-second OHLCV candles. |
| `GET` | `/api/ticker/{symbol}` | Session stats (last/open/high/low/volume). |

Errors are RFC 7807 problem details: `400` invalid request, `404` unknown
symbol/order, `422` order rejected by the engine.

### WebSocket (STOMP over `/ws`)

| Topic | Payload | Cadence |
|---|---|---|
| `/topic/trades.{symbol}` | Each trade print | Immediate |
| `/topic/orders.{symbol}` | Order lifecycle updates (accepted/filled/cancelled) | Immediate |
| `/topic/depth.{symbol}` | Top-12-level book snapshot | Conflated, 250 ms |
| `/topic/ticker.{symbol}` | Session stats | Conflated, 250 ms |
| `/topic/candles.{symbol}` | Current candle | Conflated, 250 ms |

## Project layout

```
backend/
  src/main/java/io/matchbook/
    domain/        OrderBook, PriceLevel, Order, Trade, EngineEvent   ← pure Java
    application/   SymbolEngine, ExchangeService, MarketDataService   ← use cases
    adapters/
      rest/        controllers, validation, problem-detail errors
      ws/          STOMP config, broadcaster, conflation scheduler
      dto/         API representations (decimal prices live here only)
      sim/         market-maker / noise-trader bot
frontend/
  src/app/
    core/          models, ApiService, StreamService, ExchangeStore
    components/    ticker bar, candle chart, order book, tape, ticket, blotter
```

## Honest limitations

This is a demonstration of exchange mechanics, not a production venue: state
is in-memory (no persistence or recovery), there are no user accounts,
positions or risk checks, and it runs as a single node. Each of those is an
adapter away — the event-stream boundary is where a journal, an auth layer,
or a replication log would plug in.
