import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { ExchangeStore } from '../core/exchange-store.service';
import { DepthLevel } from '../core/models';

interface LadderRow extends DepthLevel {
  barWidth: number;
}

@Component({
  selector: 'app-order-book',
  imports: [DecimalPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="panel-title">Order Book</div>
    <div class="ladder">
      <div class="ladder-head">
        <span>Price</span><span>Size</span><span>Orders</span>
      </div>
      <div class="side asks">
        @for (row of asks(); track row.price) {
          <button class="row ask" (click)="prefill(row.price)">
            <span class="bar" [style.width.%]="row.barWidth"></span>
            <span class="price">{{ row.price | number: '1.2-2' }}</span>
            <span class="qty">{{ row.quantity | number }}</span>
            <span class="count">{{ row.orderCount }}</span>
          </button>
        } @empty {
          <div class="placeholder">No asks</div>
        }
      </div>
      <div class="spread-row">
        <span>{{ spread() === null ? '—' : (spread() | number: '1.2-2') }}</span>
        <span class="spread-label">spread</span>
      </div>
      <div class="side bids">
        @for (row of bids(); track row.price) {
          <button class="row bid" (click)="prefill(row.price)">
            <span class="bar" [style.width.%]="row.barWidth"></span>
            <span class="price">{{ row.price | number: '1.2-2' }}</span>
            <span class="qty">{{ row.quantity | number }}</span>
            <span class="count">{{ row.orderCount }}</span>
          </button>
        } @empty {
          <div class="placeholder">No bids</div>
        }
      </div>
    </div>
  `,
  styles: `
    :host { display: flex; flex-direction: column; min-height: 0; }
    .ladder { display: flex; flex-direction: column; min-height: 0; overflow-y: auto; }
    .ladder-head, .row {
      display: grid;
      grid-template-columns: 1fr 1fr 3.5rem;
      gap: 0.5rem;
      padding: 0.12rem 0.6rem;
      font-variant-numeric: tabular-nums;
    }
    .ladder-head {
      color: var(--text-dim);
      font-size: 0.68rem;
      text-transform: uppercase;
      letter-spacing: 0.06em;
      padding-bottom: 0.3rem;
    }
    .ladder-head span:not(:first-child), .qty, .count { text-align: right; }
    /* Best ask sits just above the spread; best bid just below it. */
    .asks { display: flex; flex-direction: column-reverse; }
    .row {
      position: relative;
      border: 0;
      background: none;
      color: var(--text);
      font: inherit;
      font-size: 0.78rem;
      cursor: pointer;
      text-align: left;
    }
    .row:hover { outline: 1px solid var(--border-strong); }
    .bar {
      position: absolute;
      right: 0; top: 0; bottom: 0;
      opacity: 0.14;
      pointer-events: none;
    }
    .ask .bar { background: var(--red); }
    .bid .bar { background: var(--green); }
    .ask .price { color: var(--red); }
    .bid .price { color: var(--green); }
    .count { color: var(--text-dim); }
    .spread-row {
      display: flex;
      justify-content: center;
      gap: 0.5rem;
      padding: 0.25rem 0;
      margin: 0.15rem 0;
      border-top: 1px solid var(--border);
      border-bottom: 1px solid var(--border);
      font-size: 0.75rem;
      font-variant-numeric: tabular-nums;
    }
    .spread-label { color: var(--text-dim); }
    .placeholder { color: var(--text-dim); font-size: 0.75rem; padding: 0.4rem 0.6rem; }
  `,
})
export class OrderBookComponent {
  private readonly store = inject(ExchangeStore);

  readonly bids = computed(() => this.toRows(this.store.depth()?.bids ?? []));
  readonly asks = computed(() => this.toRows(this.store.depth()?.asks ?? []));

  readonly spread = computed<number | null>(() => {
    const depth = this.store.depth();
    if (!depth?.bids.length || !depth.asks.length) {
      return null;
    }
    return depth.asks[0].price - depth.bids[0].price;
  });

  prefill(price: number): void {
    this.store.ticketPrice.set(price);
  }

  private toRows(levels: DepthLevel[]): LadderRow[] {
    const max = Math.max(1, ...levels.map((l) => l.quantity));
    return levels.map((l) => ({ ...l, barWidth: (l.quantity / max) * 100 }));
  }
}
