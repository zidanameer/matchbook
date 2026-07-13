import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { ExchangeStore } from '../core/exchange-store.service';
import { Order } from '../core/models';

@Component({
  selector: 'app-open-orders',
  imports: [DecimalPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="panel-title">My Orders</div>
    <div class="blotter">
      <div class="head">
        <span>Sym</span><span>Side</span><span>Type</span><span>Price</span>
        <span>Filled</span><span>Status</span><span></span>
      </div>
      @for (order of store.myOrders(); track order.symbol + ':' + order.id) {
        <div class="row">
          <span>{{ order.symbol }}</span>
          <span [class.buy]="order.side === 'BUY'" [class.sell]="order.side === 'SELL'">
            {{ order.side }}
          </span>
          <span class="dim">{{ order.type }}</span>
          <span>{{ order.price === null ? 'MKT' : (order.price | number: '1.2-2') }}</span>
          <span>{{ order.filled | number }} / {{ order.quantity | number }}</span>
          <span class="status" [attr.data-status]="order.status">{{ statusLabel(order) }}</span>
          <span>
            @if (isOpen(order)) {
              <button class="cancel" (click)="store.cancelOrder(order)">✕</button>
            }
          </span>
        </div>
      } @empty {
        <div class="placeholder">No orders yet — use the ticket to trade against the bots.</div>
      }
    </div>
  `,
  styles: `
    :host { display: flex; flex-direction: column; min-height: 0; }
    .blotter { overflow-y: auto; min-height: 0; }
    .head, .row {
      display: grid;
      grid-template-columns: 3rem 2.8rem 3.5rem 1fr 1fr 5.6rem 1.6rem;
      gap: 0.5rem;
      align-items: center;
      padding: 0.15rem 0.6rem;
      font-size: 0.76rem;
      font-variant-numeric: tabular-nums;
    }
    .head {
      color: var(--text-dim);
      font-size: 0.68rem;
      text-transform: uppercase;
      letter-spacing: 0.06em;
      padding-bottom: 0.3rem;
    }
    .buy { color: var(--green); }
    .sell { color: var(--red); }
    .dim { color: var(--text-dim); }
    .status { font-size: 0.68rem; }
    .status[data-status='FILLED'] { color: var(--green); }
    .status[data-status='CANCELLED'] { color: var(--text-dim); }
    .status[data-status='PARTIALLY_FILLED'] { color: var(--amber); }
    .cancel {
      border: 1px solid var(--border);
      background: none;
      color: var(--text-dim);
      border-radius: 3px;
      cursor: pointer;
      font-size: 0.65rem;
      line-height: 1.1rem;
      width: 1.4rem;
    }
    .cancel:hover { color: var(--red); border-color: var(--red); }
    .placeholder { color: var(--text-dim); font-size: 0.75rem; padding: 0.4rem 0.6rem; }
  `,
})
export class OpenOrdersComponent {
  readonly store = inject(ExchangeStore);

  isOpen(order: Order): boolean {
    return order.status === 'NEW' || order.status === 'PARTIALLY_FILLED';
  }

  statusLabel(order: Order): string {
    return order.status === 'PARTIALLY_FILLED' ? 'PARTIAL' : order.status;
  }
}
