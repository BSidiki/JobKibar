import {
  Component,
  DestroyRef,
  ElementRef,
  afterNextRender,
  computed,
  inject,
  input,
  signal,
} from '@angular/core';

export interface ChartPoint {
  /** Sous l'axe, en abrégé. Vide pour un point intermédiaire. */
  label: string;
  /** Au survol et pour les lecteurs d'écran. */
  name: string;
  value: number;
}

const HEIGHT = 240;
const TOP = 12;
const BOTTOM = 28;
const RIGHT = 20;

/** Évolution d'une seule valeur dans le temps : ligne, aire et valeur au survol. */
@Component({
  selector: 'app-area-chart',
  template: `
    <svg
      role="img"
      [attr.aria-label]="summary()"
      [attr.viewBox]="'0 0 ' + width() + ' ' + height"
      (pointermove)="hover($event)"
      (pointerleave)="active.set(null)"
    >
      <defs>
        <linearGradient id="area-fill" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stop-color="#0a9a45" stop-opacity="0.32" />
          <stop offset="1" stop-color="#0a9a45" stop-opacity="0.06" />
        </linearGradient>
      </defs>
      @for (tick of ticks(); track tick) {
        <line
          class="grid"
          [attr.x1]="left()"
          [attr.x2]="width() - 8"
          [attr.y1]="y(tick)"
          [attr.y2]="y(tick)"
        />
        <text class="tick" text-anchor="end" [attr.x]="left() - 10" [attr.y]="y(tick) + 4">
          {{ format(tick) }}
        </text>
      }
      <path fill="url(#area-fill)" [attr.d]="area()" />
      <path class="line" [attr.d]="line()" />
      @for (point of plotted(); track $index) {
        @if (point.label || active() === $index) {
          <circle
            [attr.cx]="point.x"
            [attr.cy]="point.y"
            [attr.r]="active() === $index ? 6 : 4.5"
          />
        }
        <text class="tick" text-anchor="middle" [attr.x]="point.x" [attr.y]="height - 6">
          {{ point.label }}
        </text>
      }
      @if (shown(); as point) {
        <line
          class="cross"
          [attr.x1]="point.x"
          [attr.x2]="point.x"
          [attr.y1]="point.y + 7"
          [attr.y2]="height - 28"
        />
      }
    </svg>
    @if (shown(); as point) {
      <div
        class="tip"
        aria-hidden="true"
        [style.left.%]="(point.x / width()) * 100"
        [style.top.px]="point.y"
        [class.below]="point.y < 70"
        [class.start]="point.x < 90"
        [class.end]="point.x > width() - 90"
      >
        {{ point.name }}<strong>{{ format(point.value) }} {{ unit() }}</strong>
      </div>
    }
  `,
  styles: `
    :host {
      display: block;
      position: relative;
    }
    svg {
      display: block;
      width: 100%;
      height: 240px;
    }
    .grid {
      stroke: #e6e9ee;
    }
    .cross {
      stroke: var(--primary);
      stroke-dasharray: 3 3;
    }
    .tick {
      fill: #39424e;
      font-size: 13px;
    }
    .line {
      fill: none;
      stroke: #0a7a33;
      stroke-width: 2.5;
      stroke-linejoin: round;
    }
    circle {
      fill: #fff;
      stroke: #0a7a33;
      stroke-width: 2.5;
    }
    .tip {
      position: absolute;
      padding: 0.4rem 0.75rem;
      color: #fff;
      font-size: 0.8125rem;
      line-height: 1.35;
      white-space: nowrap;
      background: #01391f;
      border-radius: 6px;
      pointer-events: none;
      transform: translate(-50%, calc(-100% - 14px));
    }
    .tip.below {
      transform: translate(-50%, 14px);
    }
    .tip.start {
      margin-left: 60px;
    }
    .tip.end {
      margin-left: -60px;
    }
    .tip strong {
      display: block;
    }
  `,
})
export class AreaChart {
  readonly points = input.required<ChartPoint[]>();
  /** Ce qui est compté, au pluriel. */
  readonly unit = input('');

  protected readonly height = HEIGHT;
  /** Largeur réelle : le texte garde ainsi sa taille quelle que soit celle du graphique. */
  protected readonly width = signal(640);
  protected readonly active = signal<number | null>(null);

  protected readonly ticks = computed(() =>
    niceTicks(Math.max(...this.points().map((point) => point.value), 0)),
  );
  protected readonly left = computed(() => 22 + format(this.ticks().at(-1) ?? 0).length * 7.5);
  protected readonly plotted = computed(() => {
    const points = this.points();
    const start = this.left() + 14;
    const step = (this.width() - RIGHT - start) / Math.max(1, points.length - 1);
    return points.map((point, index) => ({
      ...point,
      x: start + index * step,
      y: this.y(point.value),
    }));
  });
  protected readonly line = computed(
    () =>
      'M' +
      this.plotted()
        .map(({ x, y }) => `${x} ${y}`)
        .join('L'),
  );
  protected readonly area = computed(() => {
    const points = this.plotted();
    return points.length
      ? `${this.line()}L${points[points.length - 1].x} ${this.y(0)}L${points[0].x} ${this.y(0)}Z`
      : '';
  });
  protected readonly shown = computed(() => {
    const index = this.active();
    return index === null ? null : this.plotted()[index];
  });
  protected readonly summary = computed(() =>
    this.points()
      .map((point) => `${point.name} : ${format(point.value)} ${this.unit()}`)
      .join(' ; '),
  );
  protected readonly format = format;

  constructor() {
    const host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
    const destroyed = inject(DestroyRef);
    afterNextRender(() => {
      if (typeof ResizeObserver === 'undefined') {
        return;
      }
      const observer = new ResizeObserver(([entry]) => {
        if (entry.contentRect.width) {
          this.width.set(Math.round(entry.contentRect.width));
        }
      });
      observer.observe(host);
      destroyed.onDestroy(() => observer.disconnect());
    });
  }

  protected y(value: number): number {
    const top = this.ticks().at(-1) || 1;
    return TOP + (1 - value / top) * (HEIGHT - TOP - BOTTOM);
  }

  /** Le point le plus proche suffit : inutile de viser la ligne. */
  protected hover(event: PointerEvent): void {
    const { left, width } = (event.currentTarget as Element).getBoundingClientRect();
    const x = ((event.clientX - left) / width) * this.width();
    const distances = this.plotted().map((point) => Math.abs(point.x - x));
    this.active.set(distances.length ? distances.indexOf(Math.min(...distances)) : null);
  }
}

const numbers = new Intl.NumberFormat('fr');
const format = (value: number) => numbers.format(value);

/** Graduations entières et rondes, de zéro à une valeur au moins égale au maximum. */
export function niceTicks(max: number, count = 5): number[] {
  const raw = Math.max(max, 1) / count;
  const magnitude = 10 ** Math.floor(Math.log10(raw));
  const step = Math.max(
    1,
    ([1, 2, 2.5, 5, 10].find((factor) => factor * magnitude >= raw) ?? 10) * magnitude,
  );
  const rounded = Number.isInteger(step) ? step : Math.ceil(step);
  const last = Math.ceil(Math.max(max, 1) / rounded);
  return Array.from({ length: last + 1 }, (_, index) => index * rounded);
}
