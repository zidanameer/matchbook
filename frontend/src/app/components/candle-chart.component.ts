import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { ExchangeStore } from '../core/exchange-store.service';

interface CandleShape {
  x: number;
  wickTop: number;
  wickBottom: number;
  bodyTop: number;
  bodyHeight: number;
  width: number;
  up: boolean;
}

interface GridLine {
  y: number;
  label: string;
}

const VIEW_WIDTH = 640;
const VIEW_HEIGHT = 300;
const PAD = { top: 12, right: 56, bottom: 8, left: 8 };
const VISIBLE_CANDLES = 60;

/**
 * Hand-rolled SVG candlestick chart — no charting library. Geometry is pure
 * computed state derived from the candle signal, so the chart re-renders
 * exactly when new data arrives and never otherwise.
 */
@Component({
  selector: 'app-candle-chart',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="panel-title">
      {{ store.symbol() }} · 5s candles
      <span class="hint">last {{ candles().length }} bars</span>
    </div>
    <div class="chart-body">
      @if (candles().length > 1) {
        <svg [attr.viewBox]="'0 0 ' + viewWidth + ' ' + viewHeight" preserveAspectRatio="none">
          @for (line of gridLines(); track line.y) {
            <line class="grid" [attr.x1]="0" [attr.x2]="viewWidth - 52"
                  [attr.y1]="line.y" [attr.y2]="line.y" />
          }
          @for (c of shapes(); track c.x) {
            <g [class.up]="c.up" [class.down]="!c.up">
              <line class="wick" [attr.x1]="c.x + c.width / 2" [attr.x2]="c.x + c.width / 2"
                    [attr.y1]="c.wickTop" [attr.y2]="c.wickBottom" />
              <rect class="body" [attr.x]="c.x" [attr.y]="c.bodyTop"
                    [attr.width]="c.width" [attr.height]="c.bodyHeight" />
            </g>
          }
        </svg>
        <div class="labels">
          @for (line of gridLines(); track line.y) {
            <span class="label" [style.top.%]="(line.y / viewHeight) * 100">{{ line.label }}</span>
          }
        </div>
      } @else {
        <div class="placeholder">Collecting candles…</div>
      }
    </div>
  `,
  styles: `
    :host { display: flex; flex-direction: column; min-height: 0; }
    .chart-body { position: relative; flex: 1; min-height: 0; }
    svg { width: 100%; height: 100%; display: block; }
    .grid { stroke: var(--border); stroke-width: 1; }
    .up .wick { stroke: var(--green); }
    .up .body { fill: var(--green); }
    .down .wick { stroke: var(--red); }
    .down .body { fill: var(--red); }
    .labels { position: absolute; inset: 0; pointer-events: none; }
    .label {
      position: absolute;
      right: 4px;
      transform: translateY(-50%);
      color: var(--text-dim);
      font-size: 0.68rem;
      font-variant-numeric: tabular-nums;
    }
    .hint { color: var(--text-dim); font-weight: 400; margin-left: 0.5rem; }
    .placeholder {
      display: grid;
      place-items: center;
      height: 100%;
      color: var(--text-dim);
      font-size: 0.8rem;
    }
  `,
})
export class CandleChartComponent {
  readonly store = inject(ExchangeStore);
  readonly viewWidth = VIEW_WIDTH;
  readonly viewHeight = VIEW_HEIGHT;

  readonly candles = computed(() => this.store.candles().slice(-VISIBLE_CANDLES));

  private readonly priceRange = computed(() => {
    const candles = this.candles();
    if (candles.length === 0) {
      return { min: 0, max: 1 };
    }
    const min = Math.min(...candles.map((c) => c.low));
    const max = Math.max(...candles.map((c) => c.high));
    const pad = Math.max((max - min) * 0.08, 0.01);
    return { min: min - pad, max: max + pad };
  });

  readonly shapes = computed<CandleShape[]>(() => {
    const candles = this.candles();
    const slotWidth = (VIEW_WIDTH - PAD.left - PAD.right) / VISIBLE_CANDLES;
    const bodyWidth = slotWidth * 0.65;
    return candles.map((c, i) => {
      const x = PAD.left + i * slotWidth + (slotWidth - bodyWidth) / 2;
      const openY = this.toY(c.open);
      const closeY = this.toY(c.close);
      return {
        x,
        width: bodyWidth,
        wickTop: this.toY(c.high),
        wickBottom: this.toY(c.low),
        bodyTop: Math.min(openY, closeY),
        bodyHeight: Math.max(Math.abs(openY - closeY), 1),
        up: c.close >= c.open,
      };
    });
  });

  readonly gridLines = computed<GridLine[]>(() => {
    const { min, max } = this.priceRange();
    const lines: GridLine[] = [];
    for (let i = 0; i <= 4; i++) {
      const price = max - ((max - min) * i) / 4;
      lines.push({ y: this.toY(price), label: price.toFixed(2) });
    }
    return lines;
  });

  private toY(price: number): number {
    const { min, max } = this.priceRange();
    const plotHeight = VIEW_HEIGHT - PAD.top - PAD.bottom;
    return PAD.top + ((max - price) / (max - min)) * plotHeight;
  }
}
