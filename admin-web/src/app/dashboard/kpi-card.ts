import { DecimalPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { Indicator } from '../core/models';
import { Icon } from '../shared/icon';
import { IconName } from '../shared/icon-paths';

/** Indicateur chiffré, avec son évolution sur trente jours. */
@Component({
  selector: 'app-kpi-card',
  imports: [DecimalPipe, Icon],
  template: `
    <span class="tile"><app-icon [name]="icon()" /></span>
    <div>
      <strong>{{ indicator().total | number }}</strong>
      <span class="label">{{ label() }}</span>
      <span class="trend" [class.down]="change() < 0" [class.flat]="!change()">
        {{ trend() }}<span class="visually-hidden"> en 30 jours</span>
      </span>
    </div>
  `,
  styles: `
    :host {
      display: flex;
      align-items: center;
      gap: 1rem;
      padding: 1.1rem 1.25rem;
      background: var(--tone-card);
      border: 1px solid var(--tone-bg);
      border-radius: 12px;
    }
    .tile {
      display: inline-flex;
      padding: 0.8rem;
      color: var(--tone-icon, var(--tone));
      font-size: 1.6rem;
      background: var(--tone-bg);
      border-radius: 12px;
    }
    div {
      min-width: 0;
    }
    strong {
      display: block;
      font: 700 1.6rem/1.15 var(--title-font);
    }
    .label {
      display: block;
    }
    .trend {
      color: #0a7a33;
      font-weight: 600;
    }
    .down {
      color: var(--accent);
    }
    .flat {
      color: var(--muted);
    }
    @media (max-width: 40rem) {
      :host {
        gap: 0.55rem;
        padding: 0.75rem 0.6rem;
      }
      .tile {
        padding: 0.45rem;
        font-size: 1.2rem;
        border-radius: 9px;
      }
      strong {
        font-size: 1.25rem;
      }
    }
  `,
  host: { '[class]': "'tone-' + tone()", title: 'Évolution sur 30 jours' },
})
export class KpiCard {
  readonly icon = input.required<IconName>();
  readonly label = input.required<string>();
  readonly tone = input.required<string>();
  readonly indicator = input.required<Indicator>();

  protected readonly change = computed(
    () => this.indicator().total - this.indicator().thirtyDaysAgo,
  );
  /** En pourcentage ; en nombre quand il n'y avait rien trente jours plus tôt. */
  protected readonly trend = computed(() => {
    const change = this.change();
    const before = this.indicator().thirtyDaysAgo;
    if (!change) {
      return '= 0';
    }
    const sign = change > 0 ? '+' : '−';
    return before
      ? `${sign}${Math.max(1, Math.round((Math.abs(change) / before) * 100))} %`
      : `${sign}${Math.abs(change)}`;
  });
}
