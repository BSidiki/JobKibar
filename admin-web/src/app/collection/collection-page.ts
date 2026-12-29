import { Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CollectionReport } from '../core/collection';
import { AreaChart, ChartPoint } from '../shared/charts/area-chart';
import { monthNames } from '../shared/charts/months';
import { Icon } from '../shared/icon';
import { PageHeader } from '../shared/page-header';
import { StatCard } from '../shared/stat-card';
import { ReferenceLinks } from './reference-links';
import { SourceStates } from './source-states';

/** Vue d'ensemble de la collecte et des référentiels. */
@Component({
  selector: 'app-collection-page',
  imports: [AreaChart, Icon, PageHeader, ReferenceLinks, RouterLink, SourceStates, StatCard],
  template: `
    <app-page-header
      icon="database"
      heading="Collecte & Référentiels"
      subtitle="Avis reçus des sources officielles, organismes, catégories et doublons."
    >
      <a class="button primary" routerLink="/collecte/avis"
        ><app-icon name="search" />Voir les avis détectés</a
      >
    </app-page-header>
    @if (report.failed()) {
      <div class="alert" role="alert">
        Les chiffres n'ont pas pu être chargés.
        <button type="button" class="button quiet" (click)="report.refresh()">Réessayer</button>
      </div>
    }
    @let overview = report.overview();
    <div class="stats">
      <app-stat-card
        icon="broadcast"
        tone="green"
        label="Sources officielles"
        [value]="overview?.sources?.total"
        [indicator]="overview?.sources"
      />
      <app-stat-card
        icon="building-community"
        tone="blue"
        label="Organismes"
        [value]="overview?.organizations?.total"
        [indicator]="overview?.organizations"
      />
      <app-stat-card
        icon="stack-2"
        tone="gold"
        label="Catégories"
        [value]="overview?.categories?.total"
        [indicator]="overview?.categories"
      />
      <app-stat-card icon="copy" tone="red" label="Doublons" [value]="overview?.duplicates" />
    </div>
    <div class="columns">
      <section class="card" aria-labelledby="months-title">
        <h2 id="months-title">Collecte des avis (6 derniers mois)</h2>
        @if (overview) {
          <app-area-chart unit="avis déposés" [points]="months()" />
        }
      </section>
      <app-source-states />
    </div>
    <app-reference-links />
  `,
  styles: `
    .stats {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr));
      gap: 1rem;
      margin-bottom: 1.25rem;
    }
    .columns {
      display: grid;
      grid-template-columns: minmax(0, 1fr) 23.5rem;
      gap: 1.25rem;
    }
    @media (max-width: 75rem) {
      .columns {
        grid-template-columns: minmax(0, 1fr);
      }
    }
  `,
})
export class CollectionPage {
  protected readonly report = inject(CollectionReport);
  protected readonly months = computed<ChartPoint[]>(() =>
    (this.report.overview()?.collectedByMonth ?? []).map(({ month, count }) => ({
      ...monthNames(month),
      value: count,
    })),
  );

  constructor() {
    this.report.refresh();
  }
}
