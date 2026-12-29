import { Component, booleanAttribute, computed, input, signal } from '@angular/core';

export interface DonutPart {
  label: string;
  /** Nom complet, au survol et pour les lecteurs d'écran. */
  name: string;
  value: number;
  color: string;
}

const RADIUS = 40;
const LENGTH = 2 * Math.PI * RADIUS;
const GAP = 1.6;

/** Répartition d'un total. La légende donne chaque part : la couleur n'est jamais seule à la désigner. */
@Component({
  selector: 'app-donut-chart',
  template: `
    <div class="ring">
      <svg viewBox="0 0 100 100" aria-hidden="true">
        @if (!total()) {
          <circle cx="50" cy="50" r="40" stroke="#e2e5ea" />
        }
        @for (arc of arcs(); track arc.label) {
          <circle
            cx="50"
            cy="50"
            r="40"
            [attr.stroke]="arc.color"
            [attr.stroke-dasharray]="arc.dash"
            [attr.stroke-dashoffset]="arc.offset"
            (pointerenter)="active.set(arc.label)"
            (pointerleave)="active.set(null)"
          />
        }
      </svg>
      <p aria-hidden="true">
        <strong>{{ center() }}</strong>
        {{ shown()?.name ?? unit() }}
      </p>
    </div>
    <ul [class.counts]="legend() === 'count'">
      @for (part of shares(); track part.label) {
        <li (pointerenter)="active.set(part.label)" (pointerleave)="active.set(null)">
          <span class="dot" [style.background]="part.color"></span>
          <span aria-hidden="true">{{ part.label }}</span>
          <span class="visually-hidden">{{ part.name }}, {{ part.value }} :</span>
          @if (legend() === 'count') {
            <span aria-hidden="true">({{ part.value }})</span>
          } @else {
            <strong>{{ part.share }} %</strong>
          }
        </li>
      }
    </ul>
  `,
  styles: `
    :host {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: center;
      gap: 1rem 2rem;
    }
    .ring {
      position: relative;
      width: var(--ring, 12rem);
    }
    svg {
      display: block;
      transform: rotate(-90deg);
    }
    circle {
      fill: none;
      stroke-width: 15;
    }
    p {
      position: absolute;
      inset: 0;
      display: grid;
      align-content: center;
      margin: 0;
      padding: 0 2.6rem;
      text-align: center;
      line-height: 1.25;
      pointer-events: none;
    }
    p strong {
      font: 700 1.5rem/1.2 var(--title-font);
    }
    ul {
      display: grid;
      gap: 1rem;
      margin: 0;
      padding: 0;
      list-style: none;
    }
    li {
      display: grid;
      grid-template-columns: auto 1fr auto;
      align-items: center;
      gap: 0.6rem;
    }
    li span {
      white-space: nowrap;
    }
    .counts {
      gap: 0.6rem;
    }
    .counts li {
      display: flex;
    }
    li strong {
      text-align: right;
      font-variant-numeric: tabular-nums;
    }
    .dot {
      width: 0.9rem;
      height: 0.9rem;
      border-radius: 50%;
    }
  `,
})
export class DonutChart {
  readonly parts = input.required<DonutPart[]>();
  /** Ce qui est compté, au pluriel. */
  readonly unit = input.required<string>();
  readonly legend = input<'share' | 'count'>('share');

  /** Écrit « 5,6 M » au centre plutôt qu'un grand nombre entier. */
  readonly compact = input(false, { transform: booleanAttribute });

  protected readonly center = computed(() =>
    new Intl.NumberFormat(
      'fr',
      this.compact() ? { notation: 'compact', maximumFractionDigits: 1 } : {},
    ).format(this.shown()?.value ?? this.total()),
  );
  protected readonly active = signal<string | null>(null);
  protected readonly total = computed(() =>
    this.parts().reduce((sum, part) => sum + part.value, 0),
  );
  protected readonly shares = computed(() =>
    this.parts().map((part) => ({
      ...part,
      share: this.total() ? Math.round((part.value / this.total()) * 100) : 0,
    })),
  );
  protected readonly shown = computed(
    () => this.parts().find((part) => part.label === this.active()) ?? null,
  );
  protected readonly arcs = computed(() => {
    const parts = this.parts().filter((part) => part.value > 0);
    const gap = parts.length > 1 ? GAP : 0;
    let start = 0;
    return parts.map((part) => {
      const length = (part.value / this.total()) * LENGTH;
      const visible = Math.max(length - gap, 0.5);
      const arc = { ...part, dash: `${visible} ${LENGTH - visible}`, offset: -start };
      start += length;
      return arc;
    });
  });
}
