import { ChangeDetectionStrategy, Component, OnInit, inject } from '@angular/core';
import { ExchangeStore } from './core/exchange-store.service';
import { CandleChartComponent } from './components/candle-chart.component';
import { OpenOrdersComponent } from './components/open-orders.component';
import { OrderBookComponent } from './components/order-book.component';
import { OrderTicketComponent } from './components/order-ticket.component';
import { TickerBarComponent } from './components/ticker-bar.component';
import { TradeTapeComponent } from './components/trade-tape.component';

@Component({
  selector: 'app-root',
  imports: [
    TickerBarComponent,
    CandleChartComponent,
    OrderBookComponent,
    TradeTapeComponent,
    OrderTicketComponent,
    OpenOrdersComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-ticker-bar />
    <main class="grid">
      <section class="panel chart"><app-candle-chart /></section>
      <section class="panel book"><app-order-book /></section>
      <section class="panel tape"><app-trade-tape /></section>
      <section class="panel orders"><app-open-orders /></section>
      <section class="panel ticket"><app-order-ticket /></section>
    </main>
  `,
  styles: `
    :host { display: flex; flex-direction: column; height: 100vh; }
    .grid {
      flex: 1;
      display: grid;
      grid-template-columns: 1fr 19rem 16rem;
      grid-template-rows: minmax(0, 3fr) minmax(0, 2fr);
      grid-template-areas:
        'chart  book tape'
        'orders book ticket';
      gap: 0.5rem;
      padding: 0.5rem;
      min-height: 0;
    }
    .panel {
      display: flex;
      flex-direction: column;
      background: var(--panel);
      border: 1px solid var(--border);
      border-radius: 6px;
      min-height: 0;
      overflow: hidden;
    }
    .chart { grid-area: chart; }
    .book { grid-area: book; }
    .tape { grid-area: tape; }
    .orders { grid-area: orders; }
    .ticket { grid-area: ticket; }
  `,
})
export class AppComponent implements OnInit {
  private readonly store = inject(ExchangeStore);

  ngOnInit(): void {
    this.store.start();
  }
}
