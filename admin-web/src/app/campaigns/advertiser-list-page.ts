import { DatePipe, DecimalPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { CAMPAIGN_STATE_COLORS, KIND_LABELS } from '../commercial/labels';
import { periodOf, revenuePoints } from '../commercial/period';
import { toApiError } from '../core/api-error';
import { ADVERTISERS_URL, CAMPAIGNS_URL } from '../core/campaigns';
import { commercialReport } from '../core/commercial';
import { Flash } from '../core/flash';
import { Advertiser, CAMPAIGN_STATES, Campaign, Page } from '../core/models';
import { AreaChart } from '../shared/charts/area-chart';
import { DonutChart, DonutPart } from '../shared/charts/donut-chart';
import { Flag } from '../shared/flag';
import { Icon } from '../shared/icon';
import { pageIndex, withoutEmpty } from '../shared/list-params';
import { MoneyPipe } from '../shared/money';
import { PageHeader } from '../shared/page-header';
import { Pagination } from '../shared/pagination';
import { StatCard, changeText } from '../shared/stat-card';
import { AdvertiserDialog } from './advertiser-dialog';
import { AdvertisingTabs } from './advertising-tabs';
import { CampaignBadge } from './campaign-badge';
import { STATE_LABELS } from './labels';

/** Espace commercial : chiffres des campagnes sur six mois, et liste des annonceurs. */
@Component({
  selector: 'app-advertiser-list-page',
  imports: [
    AdvertiserDialog,
    AdvertisingTabs,
    AreaChart,
    CampaignBadge,
    DatePipe,
    DecimalPipe,
    DonutChart,
    Flag,
    Icon,
    MoneyPipe,
    PageHeader,
    Pagination,
    RouterLink,
    StatCard,
  ],
  templateUrl: './advertiser-list-page.html',
  styleUrls: [
    '../shared/list.css',
    '../commercial/panels.css',
    '../commercial/search.css',
    './advertiser-list-page.css',
  ],
})
export class AdvertiserListPage {
  readonly q = input<string>();
  readonly page = input<string>();

  private readonly router = inject(Router);
  private readonly flash = inject(Flash);

  protected readonly kinds = KIND_LABELS;
  protected readonly items = httpResource<Page<Advertiser>>(() => ({
    url: ADVERTISERS_URL,
    params: withoutEmpty({ q: this.q(), sort: 'name', size: 10, page: pageIndex(this.page()) }),
  }));
  protected readonly loadError = computed(() => {
    const error = this.items.error();
    return error ? toApiError(error) : null;
  });
  private readonly campaignPage = httpResource<Page<Campaign>>(() => ({
    url: CAMPAIGNS_URL,
    params: { sort: 'createdAt,desc', size: 4 },
  }));
  protected readonly campaigns = computed(() =>
    this.campaignPage.hasValue() ? this.campaignPage.value() : null,
  );
  protected readonly report = commercialReport(computed(() => periodOf('6-mois')));
  protected readonly points = computed(() =>
    revenuePoints(this.report.value(), ({ campaigns }) => campaigns),
  );
  protected readonly growth = computed(() => {
    const report = this.report.value();
    return report && changeText(report.revenue.campaigns, report.previousRevenue.campaigns, true);
  });
  protected readonly states = computed<DonutPart[]>(() => {
    const counts = this.report.value()?.campaignsByState;
    return counts
      ? CAMPAIGN_STATES.map((state) => ({
          label: STATE_LABELS[state],
          name: STATE_LABELS[state],
          value: counts.find((item) => item.state === state)?.count ?? 0,
          color: CAMPAIGN_STATE_COLORS[state],
        }))
      : [];
  });
  protected readonly total = computed(() =>
    this.report.value()?.campaignsByState.reduce((sum, { count }) => sum + count, 0),
  );
  protected readonly creating = signal(false);
  protected readonly editing = signal<Advertiser | null>(null);

  protected search(q: string): void {
    void this.router.navigate([], { queryParams: { q: q.trim() || null } });
  }

  protected onSaved(advertiser: Advertiser): void {
    this.flash.success(`Annonceur « ${advertiser.name} » enregistré.`);
    this.closeForm();
    this.items.reload();
  }

  protected closeForm(): void {
    this.creating.set(false);
    this.editing.set(null);
  }
}
