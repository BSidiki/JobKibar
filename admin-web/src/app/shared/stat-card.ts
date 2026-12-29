import { DecimalPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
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
      <strong>{{ value() === undefined ? '–' : (value() | number) }}</strong>
      <span>{{ label() }}</span>
      @if (note(); as text) {
        <small>{{ text }}</small>
      }
    </div>
    @if (change(); as text) {
      <span class="badge change" title="Évolution sur 30 jours"
        >{{ text }}<span class="visually-hidden"> en 30 jours</span></span
      >
    }
  `,
  styles: `
    :host {
      position: relative;
      display: flex;
      align-items: center;
      gap: 0.9rem;
      padding: 1rem;
      background: var(--tone-card);
      border: 1px solid var(--tone-bg);
      border-radius: 12px;
    }
    .tile {
      display: inline-flex;
      padding: 0.75rem;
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
    small {
      display: block;
      color: #0a7a33;
      font-size: 0.875rem;
      font-weight: 600;
    }
    .change {
      position: absolute;
      top: 0.7rem;
      right: 0.7rem;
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
  readonly note = input<string | null>(null);

  protected readonly change = computed(() => {
    const indicator = this.indicator();
    if (!indicator) {
      return null;
    }
    const change = indicator.total - indicator.thirtyDaysAgo;
    return change ? `${change > 0 ? '↑ +' : '↓ −'}${Math.abs(change)}` : '= 0';
  });
}
