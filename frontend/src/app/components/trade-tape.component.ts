import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { ExchangeStore } from '../core/exchange-store.service';

@Component({
  selector: 'app-trade-tape',
  imports: [DecimalPipe, DatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="panel-title">Time &amp; Sales</div>
    <div class="tape">
      <div class="tape-head">
        <span>Price</span><span>Size</span><span>Time</span>
      </div>
      @for (trade of store.trades(); track trade.id) {
        <div class="row" [class.buy]="trade.aggressorSide === 'BUY'"
             [class.sell]="trade.aggressorSide === 'SELL'">
          <span class="price">{{ trade.price | number: '1.2-2' }}</span>
          <span class="qty">{{ trade.quantity | number }}</span>
          <span class="time">{{ trade.timestamp | date: 'HH:mm:ss' }}</span>
        </div>
      } @empty {
        <div class="placeholder">Waiting for trades…</div>
      }
    </div>
  `,
  styles: `
    :host { display: flex; flex-direction: column; min-height: 0; }
    .tape { overflow-y: auto; min-height: 0; }
    .tape-head, .row {
      display: grid;
      grid-template-columns: 1fr 1fr 4.2rem;
      gap: 0.5rem;
      padding: 0.12rem 0.6rem;
      font-size: 0.78rem;
      font-variant-numeric: tabular-nums;
    }
    .tape-head {
      color: var(--text-dim);
      font-size: 0.68rem;
      text-transform: uppercase;
      letter-spacing: 0.06em;
      padding-bottom: 0.3rem;
    }
    .tape-head span:not(:first-child), .qty, .time { text-align: right; }
    .buy .price { color: var(--green); }
    .sell .price { color: var(--red); }
    .time { color: var(--text-dim); }
    .row:first-of-type { animation: flash 0.5s ease-out; }
    @keyframes flash {
      from { background: var(--border-strong); }
      to { background: transparent; }
    }
    .placeholder { color: var(--text-dim); font-size: 0.75rem; padding: 0.4rem 0.6rem; }
  `,
})
export class TradeTapeComponent {
  readonly store = inject(ExchangeStore);
}
