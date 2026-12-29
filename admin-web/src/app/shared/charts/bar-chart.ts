import { Component, computed, input } from '@angular/core';
import { ChartPoint, niceTicks } from './area-chart';

const numbers = new Intl.NumberFormat('fr');

/** Comparaison d'une même valeur entre quelques périodes. Chaque barre porte sa valeur. */
@Component({
  selector: 'app-bar-chart',
  template: `
    <div class="plot" role="img" [attr.aria-label]="summary()">
      @for (bar of bars(); track bar.name) {
        <div class="column" [title]="bar.name + ' : ' + bar.text + ' ' + unit()">
          <span class="value">{{ bar.text }}</span>
          <div class="bar" [style.height.%]="bar.height"></div>
          <span class="label">{{ bar.label }}</span>
        </div>
      }
    </div>
  `,
  styles: `
    .plot {
      display: flex;
      align-items: stretch;
      justify-content: space-around;
      gap: 0.75rem;
      height: 16rem;
    }
    .column {
      display: flex;
      flex: 1;
      flex-direction: column;
      align-items: center;
      justify-content: flex-end;
      min-width: 0;
    }
    .bar {
      width: min(100%, 2.6rem);
      min-height: 2px;
      background: #0a7a33;
      border-radius: 4px 4px 0 0;
    }
    .column:hover .bar {
      background: var(--primary);
    }
    .value {
      font-size: 0.8125rem;
      font-weight: 600;
      font-variant-numeric: tabular-nums;
    }
    .label {
      flex: none;
      width: 100%;
      padding-top: 0.35rem;
      color: #39424e;
      font-size: 0.8125rem;
      text-align: center;
      border-top: 1px solid var(--line-strong);
    }
  `,
})
export class BarChart {
  readonly points = input.required<ChartPoint[]>();
  /** Ce qui est compté, au pluriel. */
  readonly unit = input('');

  protected readonly bars = computed(() => {
    const top = niceTicks(Math.max(...this.points().map(({ value }) => value), 0)).at(-1) || 1;
    // Laisse de la place à la valeur, au-dessus, et au nom, au-dessous.
    return this.points().map((point) => ({
      ...point,
      text: numbers.format(point.value),
      height: (point.value / top) * 78,
    }));
  });
  protected readonly summary = computed(() =>
    this.points()
      .map(({ name, value }) => `${name} : ${numbers.format(value)} ${this.unit()}`)
      .join(' ; '),
  );
}
