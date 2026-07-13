import { Injectable, computed, inject, signal } from '@angular/core';
import { forkJoin } from 'rxjs';
import { ApiService } from './api.service';
import { Candle, Depth, Instrument, Order, PlaceOrderRequest, Ticker, Trade } from './models';
import { StreamService } from './stream.service';

const MAX_TAPE = 40;
const MAX_CANDLES = 120;

/**
 * Single source of truth for the terminal, exposed as signals. REST supplies
 * the initial snapshot for the selected symbol; the STOMP stream keeps it
 * live. Orders placed from this terminal are tracked so the blotter shows
 * only "my" orders, not the simulation bots'.
 */
@Injectable({ providedIn: 'root' })
export class ExchangeStore {
  private readonly api = inject(ApiService);
  private readonly stream = inject(StreamService);

  readonly instruments = signal<Instrument[]>([]);
  readonly symbol = signal<string>('');
  readonly depth = signal<Depth | null>(null);
  readonly trades = signal<Trade[]>([]);
  readonly candles = signal<Candle[]>([]);
  readonly ticker = signal<Ticker | null>(null);
  readonly myOrders = signal<Order[]>([]);
  readonly ticketPrice = signal<number | null>(null);
  readonly connected = this.stream.connected;

  readonly instrument = computed(() =>
    this.instruments().find((i) => i.symbol === this.symbol()),
  );

  /** Keys are `symbol:id` — order ids are only unique within one book. */
  private readonly myOrderKeys = new Set<string>();

  start(): void {
    this.api.instruments().subscribe((instruments) => {
      this.instruments.set(instruments);
      if (instruments.length > 0) {
        this.select(instruments[0].symbol);
      }
    });
  }

  select(symbol: string): void {
    if (symbol === this.symbol()) {
      return;
    }
    this.symbol.set(symbol);
    this.depth.set(null);
    this.trades.set([]);
    this.candles.set([]);
    this.ticker.set(null);
    this.ticketPrice.set(null);

    this.stream.clear();
    this.stream.subscribe(`/topic/depth.${symbol}`, (b) => this.depth.set(b as Depth));
    this.stream.subscribe(`/topic/ticker.${symbol}`, (b) => this.ticker.set(b as Ticker));
    this.stream.subscribe(`/topic/trades.${symbol}`, (b) => this.onTrade(b as Trade));
    this.stream.subscribe(`/topic/candles.${symbol}`, (b) => this.onCandle(b as Candle));
    this.stream.subscribe(`/topic/orders.${symbol}`, (b) => this.onOrderEvent(b as Order));

    forkJoin({
      depth: this.api.depth(symbol),
      trades: this.api.trades(symbol),
      candles: this.api.candles(symbol),
      ticker: this.api.ticker(symbol),
    }).subscribe(({ depth, trades, candles, ticker }) => {
      this.depth.set(depth);
      this.trades.set(trades.slice(0, MAX_TAPE));
      this.candles.set(candles);
      this.ticker.set(ticker);
    });
  }

  placeOrder(request: Omit<PlaceOrderRequest, 'symbol'>, onError: (message: string) => void): void {
    this.api.placeOrder({ ...request, symbol: this.symbol() }).subscribe({
      next: (order) => {
        this.myOrderKeys.add(`${order.symbol}:${order.id}`);
        this.upsertMyOrder(order);
      },
      error: (err) => onError(err?.error?.detail ?? 'Order rejected'),
    });
  }

  cancelOrder(order: Order): void {
    this.api.cancelOrder(order.symbol, order.id).subscribe({
      error: () => {
        // Already filled or cancelled server-side; the order stream corrects us.
      },
    });
  }

  private onTrade(trade: Trade): void {
    this.trades.update((tape) => [trade, ...tape].slice(0, MAX_TAPE));
  }

  private onCandle(candle: Candle): void {
    this.candles.update((candles) => {
      const next = [...candles];
      const last = next[next.length - 1];
      if (last && last.openTime === candle.openTime) {
        next[next.length - 1] = candle;
      } else {
        next.push(candle);
      }
      return next.slice(-MAX_CANDLES);
    });
  }

  private onOrderEvent(order: Order): void {
    if (this.myOrderKeys.has(`${order.symbol}:${order.id}`)) {
      this.upsertMyOrder(order);
    }
  }

  private upsertMyOrder(order: Order): void {
    this.myOrders.update((orders) => {
      const index = orders.findIndex((o) => o.id === order.id && o.symbol === order.symbol);
      if (index >= 0) {
        const next = [...orders];
        next[index] = order;
        return next;
      }
      return [order, ...orders].slice(0, 50);
    });
  }
}
