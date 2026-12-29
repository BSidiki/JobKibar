import { DatePipe } from '@angular/common';
import { Component, computed, inject } from '@angular/core';
import { CollectionReport } from '../core/collection';
import { DonutChart, DonutPart } from '../shared/charts/donut-chart';
import { Icon } from '../shared/icon';

/** Part des sources ouvertes à la collecte assistée, et dernier dépôt reçu. */
@Component({
  selector: 'app-source-states',
  imports: [DatePipe, DonutChart, Icon],
  template: `
    <section class="card" aria-labelledby="states-title">
      <h2 id="states-title"><app-icon name="activity" />État de la collecte</h2>
      @if (report.overview(); as overview) {
        <app-donut-chart unit="Sources" legend="count" [parts]="parts()" />
        <p [class]="overview.lastCollectedAt ? 'tone-green' : 'tone-grey'">
          <app-icon [name]="overview.lastCollectedAt ? 'circle-check' : 'info-circle'" />
          <span>
            @if (overview.lastCollectedAt; as last) {
              <strong>Dernier dépôt de la collecte</strong>
              {{ last | date: "d MMM y 'à' HH:mm" }}
            } @else {
              <strong>Aucun dépôt pour le moment</strong>
              Seules les sources autorisées sont collectées.
            }
          </span>
        </p>
      } @else {
        <p class="muted">{{ report.failed() ? 'Chiffres indisponibles.' : 'Chargement…' }}</p>
      }
    </section>
  `,
  styles: `
    h2 {
      display: flex;
      align-items: center;
      gap: 0.6rem;
    }
    h2 app-icon {
      color: #0a7a33;
      font-size: 1.4rem;
    }
    app-donut-chart {
      --ring: 9rem;
      gap: 1rem;
    }
    p {
      display: flex;
      gap: 0.75rem;
      margin: 1.1rem 0 0;
      padding: 0.6rem 0.9rem;
      font-size: 0.875rem;
      background: var(--tone-bg);
      border-radius: var(--radius);
    }
    p app-icon {
      margin-top: 0.3rem;
      color: var(--tone);
      font-size: 1.6rem;
    }
    p strong {
      display: block;
    }
  `,
})
export class SourceStates {
  protected readonly report = inject(CollectionReport);
  protected readonly parts = computed<DonutPart[]>(() => {
    const states = this.report.overview()?.sourceStates;
    if (!states) {
      return [];
    }
    const part = (label: string, value: number, color: string) => ({
      label,
      name: label,
      value,
      color,
    });
    return [
      part('Autorisées', states.authorized, '#0a7a33'),
      part('Non autorisées', states.unauthorized, '#fcc104'),
      part('Désactivées', states.inactive, '#c50011'),
    ];
  });
}
