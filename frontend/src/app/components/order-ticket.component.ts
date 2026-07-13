import { ChangeDetectionStrategy, Component, effect, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ExchangeStore } from '../core/exchange-store.service';
import { OrderType, Side } from '../core/models';

@Component({
  selector: 'app-order-ticket',
  imports: [FormsModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="panel-title">Order Ticket · {{ store.symbol() }}</div>
    <form class="ticket" (ngSubmit)="submit()">
      <div class="toggle">
        <button type="button" class="buy" [class.active]="side() === 'BUY'"
                (click)="side.set('BUY')">Buy</button>
        <button type="button" class="sell" [class.active]="side() === 'SELL'"
                (click)="side.set('SELL')">Sell</button>
      </div>
      <div class="toggle">
        <button type="button" [class.active]="type() === 'LIMIT'"
                (click)="type.set('LIMIT')">Limit</button>
        <button type="button" [class.active]="type() === 'MARKET'"
                (click)="type.set('MARKET')">Market</button>
      </div>
      <label>
        <span>Price</span>
        <input name="price" type="number" step="0.01" min="0.01"
               [disabled]="type() === 'MARKET'"
               [placeholder]="type() === 'MARKET' ? 'at market' : '0.00'"
               [ngModel]="price()" (ngModelChange)="price.set($event)" />
      </label>
      <label>
        <span>Quantity</span>
        <input name="quantity" type="number" step="1" min="1" placeholder="0"
               [ngModel]="quantity()" (ngModelChange)="quantity.set($event)" />
      </label>
      <button class="submit" [class.buy]="side() === 'BUY'" [class.sell]="side() === 'SELL'"
              type="submit" [disabled]="!valid()">
        {{ side() === 'BUY' ? 'Buy' : 'Sell' }} {{ store.symbol() }}
      </button>
      @if (error()) {
        <div class="error">{{ error() }}</div>
      }
    </form>
  `,
  styles: `
    .ticket { display: flex; flex-direction: column; gap: 0.55rem; padding: 0 0.6rem 0.6rem; }
    .toggle { display: grid; grid-template-columns: 1fr 1fr; gap: 0.35rem; }
    .toggle button {
      padding: 0.4rem 0;
      background: var(--panel-inset);
      border: 1px solid var(--border);
      border-radius: 4px;
      color: var(--text-dim);
      font: inherit;
      font-size: 0.78rem;
      cursor: pointer;
    }
    .toggle button.active { color: var(--text); border-color: var(--border-strong); }
    .toggle button.buy.active { color: var(--green); border-color: var(--green); }
    .toggle button.sell.active { color: var(--red); border-color: var(--red); }
    label { display: flex; flex-direction: column; gap: 0.25rem; font-size: 0.7rem; color: var(--text-dim); }
    input {
      padding: 0.45rem 0.5rem;
      background: var(--panel-inset);
      border: 1px solid var(--border);
      border-radius: 4px;
      color: var(--text);
      font: inherit;
      font-size: 0.85rem;
      font-variant-numeric: tabular-nums;
    }
    input:disabled { opacity: 0.45; }
    input:focus { outline: none; border-color: var(--border-strong); }
    .submit {
      padding: 0.55rem 0;
      border: 0;
      border-radius: 4px;
      font: inherit;
      font-size: 0.85rem;
      font-weight: 600;
      cursor: pointer;
      color: #0b0e14;
    }
    .submit.buy { background: var(--green); }
    .submit.sell { background: var(--red); }
    .submit:disabled { opacity: 0.35; cursor: not-allowed; }
    .error { color: var(--red); font-size: 0.75rem; }
  `,
})
export class OrderTicketComponent {
  readonly store = inject(ExchangeStore);

  readonly side = signal<Side>('BUY');
  readonly type = signal<OrderType>('LIMIT');
  readonly price = signal<number | null>(null);
  readonly quantity = signal<number | null>(null);
  readonly error = signal<string | null>(null);

  constructor() {
    // Clicking a ladder price loads it into the ticket.
    effect(() => {
      const prefill = this.store.ticketPrice();
      if (prefill !== null) {
        this.price.set(prefill);
        this.type.set('LIMIT');
      }
    });
  }

  valid(): boolean {
    const qty = this.quantity();
    if (!qty || qty < 1) {
      return false;
    }
    return this.type() === 'MARKET' || (this.price() ?? 0) > 0;
  }

  submit(): void {
    this.error.set(null);
    this.store.placeOrder(
      {
        side: this.side(),
        type: this.type(),
        price: this.type() === 'MARKET' ? null : this.price(),
        quantity: this.quantity()!,
      },
      (message) => this.error.set(message),
    );
  }
}
