export type Side = 'BUY' | 'SELL';
export type OrderType = 'LIMIT' | 'MARKET';
export type OrderStatus = 'NEW' | 'PARTIALLY_FILLED' | 'FILLED' | 'CANCELLED';

export interface Instrument {
  symbol: string;
  name: string;
  referencePrice: number;
}

export interface Order {
  id: number;
  symbol: string;
  side: Side;
  type: OrderType;
  price: number | null;
  quantity: number;
  remaining: number;
  filled: number;
  status: OrderStatus;
  timestamp: number;
}

export interface Trade {
  id: number;
  symbol: string;
  price: number;
  quantity: number;
  buyOrderId: number;
  sellOrderId: number;
  aggressorSide: Side;
  timestamp: number;
}

export interface DepthLevel {
  price: number;
  quantity: number;
  orderCount: number;
}

export interface Depth {
  symbol: string;
  bids: DepthLevel[];
  asks: DepthLevel[];
  timestamp: number;
}

export interface Candle {
  openTime: number;
  open: number;
  high: number;
  low: number;
  close: number;
  volume: number;
}

export interface Ticker {
  symbol: string;
  lastPrice: number;
  openPrice: number;
  highPrice: number;
  lowPrice: number;
  volume: number;
  tradeCount: number;
}

export interface PlaceOrderRequest {
  symbol: string;
  side: Side;
  type: OrderType;
  price: number | null;
  quantity: number;
}
