import { Component, computed, inject, input } from '@angular/core';
import { Router } from '@angular/router';
import { CommercialReport } from '../core/models';
import { ChartPoint } from '../shared/charts/area-chart';
import { monthNames } from '../shared/charts/months';
import { Icon } from '../shared/icon';

export interface Period {
  /** Jours compris, `AAAA-MM-JJ` en UTC, comme dans l'API. */
  from: string;
  to: string;
}

export const PERIODS = [
  { value: 'mois', label: 'Ce mois' },
  { value: 'mois-dernier', label: 'Mois dernier' },
  { value: '30-jours', label: '30 derniers jours' },
  { value: '6-mois', label: '6 derniers mois' },
  { value: '12-mois', label: '12 derniers mois' },
] as const;
export type PeriodName = (typeof PERIODS)[number]['value'];

/** Une valeur inconnue donne le mois en cours. */
export function periodOf(name: string | undefined, now = new Date()): Period {
  const year = now.getUTCFullYear();
  const month = now.getUTCMonth();
  const day = now.getUTCDate();
  const iso = (y: number, m: number, d: number) =>
    new Date(Date.UTC(y, m, d)).toISOString().slice(0, 10);
  const today = iso(year, month, day);
  switch (name) {
    case 'mois-dernier':
      return { from: iso(year, month - 1, 1), to: iso(year, month, 0) };
    case '30-jours':
      return { from: iso(year, month, day - 29), to: today };
    // Le mois en cours compte pour un.
    case '6-mois':
      return { from: iso(year, month - 5, 1), to: today };
    case '12-mois':
      return { from: iso(year, month - 11, 1), to: today };
    default:
      return { from: iso(year, month, 1), to: today };
  }
}

/** « 1 déc. 2026 – 29 déc. 2026 ». */
export function periodText({ from, to }: Period): string {
  const format = new Intl.DateTimeFormat('fr', { dateStyle: 'medium', timeZone: 'UTC' });
  return `${format.format(new Date(from))} – ${format.format(new Date(to))}`;
}

/** Points d'un graphique. Par jour, seul un sur sept est nommé sous l'axe. */
export function revenuePoints(
  report: CommercialReport | undefined,
  amount: (point: CommercialReport['revenueSeries'][number]) => number,
): ChartPoint[] {
  const series = report?.revenueSeries ?? [];
  const byMonth = !!series[1] && series[0].start.slice(0, 7) !== series[1].start.slice(0, 7);
  const last = series.length - 1;
  return series.map((point, index) => {
    if (byMonth) {
      return { ...monthNames(point.start.slice(0, 7)), value: amount(point) };
    }
    const date = new Date(point.start);
    const named = index === last || (index % 7 === 0 && last - index >= 5);
    return {
      label: named
        ? new Intl.DateTimeFormat('fr', { day: '2-digit', month: 'short', timeZone: 'UTC' }).format(
            date,
          )
        : '',
      name: new Intl.DateTimeFormat('fr', { dateStyle: 'medium', timeZone: 'UTC' }).format(date),
      value: amount(point),
    };
  });
}

/** Choix de la période, gardé dans l'adresse. */
@Component({
  selector: 'app-period-picker',
  imports: [Icon],
  template: `
    <app-icon name="calendar-event" />
    <select #field aria-label="Période" [title]="dates()" (change)="choose(field.value)">
      @for (item of periods; track item.value) {
        <option [value]="item.value" [selected]="item.value === (name() ?? 'mois')">
          {{ item.label }} : {{ item.dates }}
        </option>
      }
    </select>
  `,
  styles: `
    :host {
      position: relative;
      display: block;
    }
    app-icon {
      position: absolute;
      top: 0.7rem;
      left: 0.8rem;
      pointer-events: none;
    }
    select {
      padding-left: 2.5rem;
      font-weight: 500;
    }
  `,
})
export class PeriodPicker {
  readonly name = input<string>();

  private readonly router = inject(Router);
  protected readonly periods = PERIODS.map((item) => ({
    ...item,
    dates: periodText(periodOf(item.value)),
  }));
  protected readonly dates = computed(() => periodText(periodOf(this.name())));

  protected choose(periode: string): void {
    void this.router.navigate([], { queryParams: { periode }, queryParamsHandling: 'merge' });
  }
}
