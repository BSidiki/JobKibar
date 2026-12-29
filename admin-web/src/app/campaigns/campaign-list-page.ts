import { DatePipe, DecimalPipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { toApiError } from '../core/api-error';
import { CAMPAIGNS_URL, Campaigns } from '../core/campaigns';
import { CAMPAIGN_STATES, Campaign, Page } from '../core/models';
import { pageIndex, withoutEmpty } from '../shared/list-params';
import { Pagination } from '../shared/pagination';
import { Icon } from '../shared/icon';
import { MoneyPipe } from '../shared/money';
import { PageHeader } from '../shared/page-header';
import { AdvertisingTabs } from './advertising-tabs';
import { CampaignBadge } from './campaign-badge';
import { PLACEMENT_LABELS, STATE_LABELS, clickRate } from './labels';

@Component({
  selector: 'app-campaign-list-page',
  imports: [
    Icon,
    MoneyPipe,
    PageHeader,
    AdvertisingTabs,
    CampaignBadge,
    DatePipe,
    DecimalPipe,
    Pagination,
    RouterLink,
  ],
  templateUrl: './campaign-list-page.html',
  styleUrls: ['../shared/list.css', './campaign-list-page.css'],
})
export class CampaignListPage {
  readonly etat = input<string>();
  readonly annonceur = input<string>();
  readonly page = input<string>();

  protected readonly campaigns = inject(Campaigns);
  protected readonly states = CAMPAIGN_STATES.map((value) => ({
    value,
    label: STATE_LABELS[value],
  }));
  protected readonly placements = PLACEMENT_LABELS;
  protected readonly clickRate = clickRate;

  protected readonly items = httpResource<Page<Campaign>>(() => ({
    url: CAMPAIGNS_URL,
    params: withoutEmpty({
      state: this.etat(),
      advertiserId: this.annonceur(),
      sort: 'startDate,desc',
      page: pageIndex(this.page()),
    }),
  }));
  protected readonly loadError = computed(() => {
    const error = this.items.error();
    return error ? toApiError(error) : null;
  });
}
