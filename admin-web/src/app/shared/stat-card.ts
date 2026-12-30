import { DecimalPipe } from '@angular/common';
import { Component, booleanAttribute, computed, input } from '@angular/core';
import { Indicator } from '../core/models';
import { Icon } from './icon';
import { IconName } from './icon-paths';

/** Nombre mis en avant. L'écart sur trente jours apparaît en haut à droite quand il est connu. */
@Component({
  selector: 'app-stat-card',
  imports: [DecimalPipe, Icon],
  template: `
    <span class="tile"><app-icon [name]="icon()" /></span>
    <div>
      <div class="line">
        <strong
          >{{ value() === undefined ? '–' : (value() | number) }}
          @if (unit(); as text) {
            <span class="unit">{{ text }}</span>
          }
        </strong>
        @if (change(); as text) {
          <span class="badge change" [title]="'Évolution ' + since()"
            >{{ text }}<span class="visually-hidden"> {{ since() }}</span></span
          >
        }
      </div>
      <span>{{ label() }}</span>
      @if (note(); as text) {
        <small>{{ text }}</small>
      }
    </div>
  `,
  styles: `
    :host {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      padding: 1rem 0.85rem;
      background: var(--tone-card);
      border: 1px solid var(--tone-bg);
      border-radius: 12px;
    }
    .tile {
      display: inline-flex;
      padding: 0.65rem;
      color: var(--tone-icon, var(--tone));
      font-size: 1.5rem;
      background: var(--tone-bg);
      border-radius: 12px;
    }
    :host > div {
      flex: 1;
      min-width: 0;
    }
    /* L'écart passe sous un nombre trop long pour lui laisser sa place. */
    .line {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: 0.2rem 0.4rem;
      margin-bottom: 0.15rem;
    }
    strong {
      font: 700 1.5rem/1.15 var(--title-font);
    }
    .unit {
      white-space: nowrap;
      font-size: 0.9rem;
    }
    small {
      display: block;
      color: #0a7a33;
      font-size: 0.875rem;
      font-weight: 600;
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
  host: { '[class]': "'tone-' + tone()" },
})
export class StatCard {
  readonly icon = input.required<IconName>();
  readonly label = input.required<string>();
  readonly tone = input.required<string>();
  /** Absent tant qu'il est inconnu. */
  readonly value = input<number>();
  /** Sert à calculer l'écart. */
  readonly indicator = input<Indicator>();
  /** Valeur de la période précédente, quand la carte porte sur une période. */
  readonly previous = input<number>();
  /** Écart en pourcentage plutôt qu'en nombre. */
  readonly relative = input(false, { transform: booleanAttribute });
  readonly unit = input<string>();
  readonly note = input<string | null>(null);

  protected readonly change = computed(() => {
    const value = this.value();
    const before = this.previous() ?? this.indicator()?.thirtyDaysAgo;
    return value === undefined || before === undefined
      ? null
      : changeText(value, before, this.relative());
  });
  protected readonly since = computed(() =>
    this.previous() === undefined ? 'en 30 jours' : 'par rapport à la période précédente',
  );
}

/** « ↑ +3 », « ↓ −2 % » ou « = 0 ». Sans pourcentage quand il n'y avait rien avant. */
export function changeText(value: number, before: number, relative = false): string {
  const change = value - before;
  if (!change) {
    return '= 0';
  }
  const size =
    relative && before
      ? `${Math.max(1, Math.round((Math.abs(change) / before) * 100)).toLocaleString('fr')} %`
      : Math.abs(change).toLocaleString('fr');
  return `${change > 0 ? '↑ +' : '↓ −'}${size}`;
}
