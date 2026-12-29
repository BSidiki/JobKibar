import { DatePipe, DecimalPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CampaignBadge } from '../campaigns/campaign-badge';
import { clickRate } from '../campaigns/labels';
import { CAMPAIGNS_URL } from '../core/campaigns';
import { PAYMENTS_URL, commercialReport } from '../core/commercial';
import { Campaign, Page, Payment } from '../core/models';
import { AreaChart } from '../shared/charts/area-chart';
import { DonutChart, DonutPart } from '../shared/charts/donut-chart';
import { Icon } from '../shared/icon';
import { MoneyPipe } from '../shared/money';
import { PageHeader } from '../shared/page-header';
import { SectionTabs } from '../shared/section-tabs';
import { StatCard, changeText } from '../shared/stat-card';
import { COMMERCIAL_TABS, PAYMENT_VIEWS, PLAN_COLORS } from './labels';
import { MethodBadge } from './method-badge';
import { PeriodPicker, periodOf, revenuePoints } from './period';

/** Tableau de bord commercial : abonnements, paiements, annonceurs et campagnes d'une période. */
@Component({
  selector: 'app-commercial-page',
  imports: [
    AreaChart,
    CampaignBadge,
    DatePipe,
    DecimalPipe,
    DonutChart,
    Icon,
    MethodBadge,
    MoneyPipe,
    PageHeader,
    PeriodPicker,
    RouterLink,
    SectionTabs,
    StatCard,
  ],
  templateUrl: './commercial-page.html',
  styleUrls: ['../shared/list.css', './panels.css', './commercial-page.css'],
})
export class CommercialPage {
  readonly periode = input<string>();

  protected readonly tabs = COMMERCIAL_TABS;
  protected readonly statuses = PAYMENT_VIEWS;
  protected readonly clickRate = clickRate;
  protected readonly report = commercialReport(computed(() => periodOf(this.periode())));
  private readonly paymentPage = httpResource<Page<Payment>>(() => ({
    url: PAYMENTS_URL,
    params: { size: 5 },
  }));
  protected readonly payments = computed(() =>
    this.paymentPage.hasValue() ? this.paymentPage.value().content : null,
  );
  private readonly campaignPage = httpResource<Page<Campaign>>(() => ({
    url: CAMPAIGNS_URL,
    params: { state: 'EN_COURS', sort: 'startDate,desc', size: 5 },
  }));
  protected readonly campaigns = computed(() =>
    this.campaignPage.hasValue() ? this.campaignPage.value().content : null,
  );

  protected readonly revenue = computed(() => {
    const report = this.report.value();
    if (!report) {
      return undefined;
    }
    const { premium, campaigns } = report.revenue;
    const total = premium + campaigns;
    const share = (amount: number) => (total ? Math.round((amount / total) * 100) : 0);
    return {
      total,
      previous: report.previousRevenue.premium + report.previousRevenue.campaigns,
      sources: [
        {
          icon: 'crown',
          tone: 'gold',
          label: 'Abonnements Premium',
          amount: premium,
          share: share(premium),
        },
        {
          icon: 'speakerphone',
          tone: 'violet',
          label: 'Campagnes (montants convenus)',
          amount: campaigns,
          share: share(campaigns),
        },
      ] as const,
    };
  });
  protected readonly points = computed(() =>
    revenuePoints(this.report.value(), ({ premium, campaigns }) => premium + campaigns),
  );
  protected readonly plans = computed<DonutPart[]>(() =>
    (this.report.value()?.subscribersByPlan ?? []).map(({ plan, count }, index) => ({
      label: plan,
      name: plan,
      value: count,
      color: PLAN_COLORS[index % PLAN_COLORS.length],
    })),
  );
  protected readonly performance = computed(() => {
    const report = this.report.value();
    if (!report) {
      return [];
    }
    const { audience, previousAudience, revenue, previousRevenue } = report;
    return [
      {
        icon: 'eye',
        tone: 'green',
        label: 'Affichages',
        value: audience.views.toLocaleString('fr'),
        change: changeText(audience.views, previousAudience.views, true),
      },
      {
        icon: 'pointer',
        tone: 'gold',
        label: 'Clics',
        value: audience.clicks.toLocaleString('fr'),
        change: changeText(audience.clicks, previousAudience.clicks, true),
      },
      {
        icon: 'percentage',
        tone: 'green',
        label: 'Taux de clic (CTR)',
        value: clickRate(audience.views, audience.clicks),
        change: `avant : ${clickRate(previousAudience.views, previousAudience.clicks)}`,
      },
      {
        icon: 'coins',
        tone: 'gold',
        label: 'Campagnes, en F CFA',
        value: revenue.campaigns.toLocaleString('fr'),
        change: changeText(revenue.campaigns, previousRevenue.campaigns, true),
      },
    ] as const;
  });
  protected readonly shortcuts = [
    { path: '/formules', icon: 'crown', tone: 'green', label: 'Gérer les formules Premium' },
    { path: '/paiements', icon: 'device-mobile', tone: 'gold', label: 'Suivre les paiements' },
    { path: '/campagnes/annonceurs', icon: 'users', tone: 'blue', label: 'Gérer les annonceurs' },
    {
      path: '/campagnes/nouvelle',
      icon: 'speakerphone',
      tone: 'violet',
      label: 'Lancer une campagne',
    },
  ] as const;
}
