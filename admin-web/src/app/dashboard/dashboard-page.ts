import { httpResource } from '@angular/common/http';
import { Component, computed } from '@angular/core';
import { toApiError } from '../core/api-error';
import { Dashboard } from '../core/models';
import { AreaChart, ChartPoint } from '../shared/charts/area-chart';
import { DonutChart, DonutPart } from '../shared/charts/donut-chart';
import { PageHeader } from '../shared/page-header';
import { KpiCard } from './kpi-card';

const COUNTRY_COLORS: Record<string, string> = { BF: '#c50011', ML: '#fcc104', NE: '#0a7a33' };

/** Tableau de bord général : uniquement des chiffres calculés par l'API. */
@Component({
  selector: 'app-dashboard-page',
  imports: [AreaChart, DonutChart, KpiCard, PageHeader],
  template: `
    <app-page-header heading="Tableau de bord" />
    @if (error(); as failure) {
      <div class="alert" role="alert">
        {{ failure.message }}
        <div>
          <button type="button" class="button" (click)="resource.reload()">Réessayer</button>
        </div>
      </div>
    } @else if (resource.hasValue()) {
      @let data = resource.value();
      <div class="kpis">
        <app-kpi-card
          icon="briefcase"
          tone="green"
          label="Offres publiées"
          [indicator]="data.publishedNotices"
        />
        <app-kpi-card
          icon="users"
          tone="violet"
          label="Candidats inscrits"
          [indicator]="data.candidates"
        />
        <app-kpi-card
          icon="building-community"
          tone="gold"
          label="Organismes"
          [indicator]="data.organizations"
        />
        <app-kpi-card
          icon="crown"
          tone="gold"
          label="Abonnés Premium"
          [indicator]="data.premiumSubscribers"
        />
      </div>
      <div class="charts">
        <section class="card" aria-labelledby="growth-title">
          <h2 id="growth-title">Évolution des offres</h2>
          <app-area-chart unit="offres en ligne" [points]="months()" />
        </section>
        <section class="card" aria-labelledby="countries-title">
          <h2 id="countries-title">Répartition par pays</h2>
          <app-donut-chart unit="Offres" [parts]="countries()" />
        </section>
      </div>
    } @else {
      <p class="muted" role="status">Chargement…</p>
    }
  `,
  styles: `
    .kpis {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(14rem, 1fr));
      gap: 1rem;
      margin-bottom: 1.25rem;
    }
    .charts {
      display: grid;
      grid-template-columns: minmax(0, 1.25fr) minmax(0, 1fr);
      gap: 1.25rem;
    }
    @media (max-width: 64rem) {
      .charts {
        grid-template-columns: minmax(0, 1fr);
      }
    }
  `,
})
export class DashboardPage {
  protected readonly resource = httpResource<Dashboard>(() => '/api/v1/admin/dashboard');
  protected readonly error = computed(() => {
    const error = this.resource.error();
    return error ? toApiError(error) : null;
  });
  protected readonly months = computed<ChartPoint[]>(() =>
    (this.resource.hasValue() ? this.resource.value().publishedByMonth : []).map(
      ({ month, count }) => ({ ...monthNames(month), value: count }),
    ),
  );
  protected readonly countries = computed<DonutPart[]>(() =>
    (this.resource.hasValue() ? this.resource.value().publishedByCountry : []).map(
      ({ countryCode, countryName, count }) => ({
        label: countryCode,
        name: countryName,
        value: count,
        color: COUNTRY_COLORS[countryCode] ?? '#6b7480',
      }),
    ),
  );
}

/** `2026-07` donne « Juil. » et « juillet 2026 ». */
function monthNames(month: string): Pick<ChartPoint, 'label' | 'name'> {
  const date = new Date(`${month}-01T00:00:00Z`);
  const format = (options: Intl.DateTimeFormatOptions) =>
    new Intl.DateTimeFormat('fr', { timeZone: 'UTC', ...options }).format(date);
  const label = format({ month: 'short' });
  return {
    label: label[0].toUpperCase() + label.slice(1),
    name: format({ month: 'long', year: 'numeric' }),
  };
}
