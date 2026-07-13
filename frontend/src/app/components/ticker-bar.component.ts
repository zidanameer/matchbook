import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { ExchangeStore } from '../core/exchange-store.service';

@Component({
  selector: 'app-ticker-bar',
  imports: [DecimalPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="brand">
      <span class="logo">▤</span> MatchBook
      <span class="conn" [class.live]="store.connected()">
        {{ store.connected() ? 'LIVE' : 'CONNECTING…' }}
      </span>
    </div>
    <nav class="tabs">
      @for (instrument of store.instruments(); track instrument.symbol) {
        <button [class.active]="instrument.symbol === store.symbol()"
                (click)="store.select(instrument.symbol)">
          {{ instrument.symbol }}
        </button>
      }
    </nav>
    @if (store.ticker(); as ticker) {
      <div class="stats">
        <span class="name">{{ store.instrument()?.name }}</span>
        <span class="last" [class.up]="change() >= 0" [class.down]="change() < 0">
          {{ ticker.lastPrice | number: '1.2-2' }}
        </span>
        <span class="chg" [class.up]="change() >= 0" [class.down]="change() < 0">
          {{ change() >= 0 ? '+' : '' }}{{ change() | number: '1.2-2' }}
          ({{ changePct() | number: '1.2-2' }}%)
        </span>
        <span class="stat"><em>H</em> {{ ticker.highPrice | number: '1.2-2' }}</span>
        <span class="stat"><em>L</em> {{ ticker.lowPrice | number: '1.2-2' }}</span>
        <span class="stat"><em>Vol</em> {{ ticker.volume | number }}</span>
        <span class="stat"><em>Trades</em> {{ ticker.tradeCount | number }}</span>
      </div>
    }
  `,
  styles: `
    :host {
      display: flex;
      align-items: center;
      gap: 1.25rem;
      padding: 0.5rem 1rem;
      border-bottom: 1px solid var(--border);
      background: var(--panel);
    }
    .brand { font-weight: 700; letter-spacing: 0.02em; display: flex; align-items: center; gap: 0.4rem; }
    .logo { color: var(--accent); }
    .conn {
      font-size: 0.6rem;
      color: var(--text-dim);
      border: 1px solid var(--border);
      border-radius: 999px;
      padding: 0.1rem 0.45rem;
      letter-spacing: 0.08em;
    }
    .conn.live { color: var(--green); border-color: var(--green); }
    .tabs { display: flex; gap: 0.25rem; }
    .tabs button {
      padding: 0.3rem 0.7rem;
      background: none;
      border: 1px solid transparent;
      border-radius: 4px;
      color: var(--text-dim);
      font: inherit;
      font-size: 0.8rem;
      cursor: pointer;
    }
    .tabs button:hover { color: var(--text); }
    .tabs button.active {
      color: var(--text);
      background: var(--panel-inset);
      border-color: var(--border);
    }
    .stats {
      display: flex;
      align-items: baseline;
      gap: 1rem;
      margin-left: auto;
      font-variant-numeric: tabular-nums;
    }
    .name { color: var(--text-dim); font-size: 0.75rem; }
    .last { font-size: 1.05rem; font-weight: 700; }
    .chg { font-size: 0.78rem; }
    .up { color: var(--green); }
    .down { color: var(--red); }
    .stat { font-size: 0.75rem; }
    .stat em { font-style: normal; color: var(--text-dim); margin-right: 0.2rem; }
  `,
})
export class TickerBarComponent {
  readonly store = inject(ExchangeStore);

  readonly change = computed(() => {
    const ticker = this.store.ticker();
    return ticker ? ticker.lastPrice - ticker.openPrice : 0;
  });

  readonly changePct = computed(() => {
    const ticker = this.store.ticker();
    return ticker && ticker.openPrice !== 0 ? (this.change() / ticker.openPrice) * 100 : 0;
  });
}
