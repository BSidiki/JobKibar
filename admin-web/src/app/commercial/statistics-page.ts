import { DecimalPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CampaignBadge } from '../campaigns/campaign-badge';
import { PLACEMENT_LABELS, clickRate } from '../campaigns/labels';
import { commercialReport } from '../core/commercial';
import { CommercialReport } from '../core/models';
import { AreaChart } from '../shared/charts/area-chart';
import { BarChart } from '../shared/charts/bar-chart';
import { DonutChart, DonutPart } from '../shared/charts/donut-chart';
import { monthNames } from '../shared/charts/months';
import { Icon } from '../shared/icon';
import { MoneyPipe } from '../shared/money';
import { PageHeader } from '../shared/page-header';
import { saveFile, toCsv } from '../shared/save-file';
import { SectionTabs } from '../shared/section-tabs';
import { StatCard } from '../shared/stat-card';
import {
  CAMPAIGN_COLOR,
  COMMERCIAL_TABS,
  METHOD_LABELS,
  PAYMENT_VIEWS,
  PLAN_COLORS,
  PREMIUM_COLOR,
} from './labels';
import { PeriodPicker, periodOf, revenuePoints } from './period';

const TABS = [
  { value: undefined, label: 'Vue générale' },
  { value: 'abonnements', label: 'Abonnements' },
  { value: 'paiements', label: 'Paiements' },
  { value: 'publicites', label: 'Publicités' },
  { value: 'utilisateurs', label: 'Utilisateurs' },
] as const;

/** Statistiques et rapports d'une période, à exporter en tableau. */
@Component({
  selector: 'app-statistics-page',
  imports: [
    AreaChart,
    BarChart,
    CampaignBadge,
    DecimalPipe,
    DonutChart,
    Icon,
    MoneyPipe,
    PageHeader,
    PeriodPicker,
    RouterLink,
    SectionTabs,
    StatCard,
  ],
  templateUrl: './statistics-page.html',
  styleUrls: ['../shared/list.css', '../shared/tabs.css', './panels.css'],
  styles: `
    .general {
      grid-template-columns: 17rem minmax(0, 1.2fr) minmax(0, 1fr);
    }
    .two {
      grid-template-columns: repeat(2, minmax(0, 1fr));
    }
    .column {
      display: grid;
      align-content: start;
      gap: 0.9rem;
    }
    .title {
      width: auto;
    }
    @media (max-width: 80rem) {
      .general,
      .two {
        grid-template-columns: minmax(0, 1fr);
      }
    }
  `,
})
export class StatisticsPage {
  readonly periode = input<string>();
  readonly onglet = input<string>();

  protected readonly sections = COMMERCIAL_TABS;
  protected readonly tabs = TABS;
  protected readonly statuses = PAYMENT_VIEWS;
  protected readonly methods = METHOD_LABELS;
  protected readonly placements = PLACEMENT_LABELS;
  protected readonly clickRate = clickRate;
  protected readonly period = computed(() => periodOf(this.periode()));
  protected readonly report = commercialReport(this.period);

  protected readonly total = computed(() => {
    const report = this.report.value();
    return (
      report && {
        now: report.revenue.premium + report.revenue.campaigns,
        before: report.previousRevenue.premium + report.previousRevenue.campaigns,
      }
    );
  });
  protected readonly candidates = computed(() =>
    (this.report.value()?.candidatesByMonth ?? []).map(({ month, count }) => ({
      ...monthNames(month),
      value: count,
    })),
  );
  protected readonly revenueParts = computed<DonutPart[]>(() => {
    const revenue = this.report.value()?.revenue;
    return revenue
      ? [
          {
            label: 'Abonnements',
            name: 'Abonnements',
            value: revenue.premium,
            color: PREMIUM_COLOR,
          },
          {
            label: 'Publicités',
            name: 'Publicités',
            value: revenue.campaigns,
            color: CAMPAIGN_COLOR,
          },
        ]
      : [];
  });
  protected readonly plans = computed<DonutPart[]>(() =>
    (this.report.value()?.subscribersByPlan ?? []).map(({ plan, count }, index) => ({
      label: plan,
      name: plan,
      value: count,
      color: PLAN_COLORS[index % PLAN_COLORS.length],
    })),
  );
  protected readonly premiumPoints = computed(() =>
    revenuePoints(this.report.value(), ({ premium }) => premium),
  );
  protected readonly campaignPoints = computed(() =>
    revenuePoints(this.report.value(), ({ campaigns }) => campaigns),
  );

  protected export(report: CommercialReport): void {
    saveFile(toCsv(reportRows(report)), `rapport-jobkibar-${report.from}-${report.to}.csv`);
  }
}

/** Le rapport en lignes « rubrique, libellé, valeur, période précédente ». */
export function reportRows(report: CommercialReport): (string | number)[][] {
  return [
    ['Rubrique', 'Libellé', 'Valeur', 'Période précédente'],
    ['Période', `du ${report.from} au ${report.to}`, '', ''],
    ['Utilisateurs', 'Candidats inscrits', report.candidates.total, report.candidates.previous],
    ['Abonnements', 'Abonnés actifs', report.subscribers.total, report.subscribers.previous],
    ...report.subscribersByPlan.map(({ plan, count }) => [
      'Abonnements',
      `Abonnés actifs, formule ${plan}`,
      count,
      '',
    ]),
    ['Paiements', 'Paiements réussis', report.payments.total, report.payments.previous],
    ...report.paymentsByMethod.map(({ method, amount }) => [
      'Paiements',
      `Montant reçu, ${method ? METHOD_LABELS[method] : 'moyen non renseigné'} (F CFA)`,
      amount,
      '',
    ]),
    [
      'Revenus',
      'Abonnements Premium (F CFA)',
      report.revenue.premium,
      report.previousRevenue.premium,
    ],
    [
      'Revenus',
      'Campagnes, montants convenus (F CFA)',
      report.revenue.campaigns,
      report.previousRevenue.campaigns,
    ],
    ['Publicités', 'Affichages', report.audience.views, report.previousAudience.views],
    ['Publicités', 'Clics', report.audience.clicks, report.previousAudience.clicks],
    ...report.placements.flatMap(({ placement, views, clicks }) => [
      ['Publicités', `Affichages, ${PLACEMENT_LABELS[placement]}`, views, ''],
      ['Publicités', `Clics, ${PLACEMENT_LABELS[placement]}`, clicks, ''],
    ]),
  ];
}
