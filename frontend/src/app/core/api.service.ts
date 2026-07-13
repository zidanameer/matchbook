import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Candle, Depth, Instrument, Order, PlaceOrderRequest, Ticker, Trade } from './models';

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);

  instruments(): Observable<Instrument[]> {
    return this.http.get<Instrument[]>('/api/instruments');
  }

  depth(symbol: string): Observable<Depth> {
    return this.http.get<Depth>(`/api/depth/${symbol}`);
  }

  trades(symbol: string): Observable<Trade[]> {
    return this.http.get<Trade[]>(`/api/trades/${symbol}`);
  }

  candles(symbol: string): Observable<Candle[]> {
    return this.http.get<Candle[]>(`/api/candles/${symbol}`);
  }

  ticker(symbol: string): Observable<Ticker> {
    return this.http.get<Ticker>(`/api/ticker/${symbol}`);
  }

  placeOrder(request: PlaceOrderRequest): Observable<Order> {
    return this.http.post<Order>('/api/orders', request);
  }

  cancelOrder(symbol: string, orderId: number): Observable<void> {
    return this.http.delete<void>(`/api/orders/${symbol}/${orderId}`);
  }
}
