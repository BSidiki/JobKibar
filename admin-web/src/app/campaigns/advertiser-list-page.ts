import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { toApiError } from '../core/api-error';
import { ADVERTISERS_URL } from '../core/campaigns';
import { Flash } from '../core/flash';
import { Advertiser, Page } from '../core/models';
import { pageIndex, withoutEmpty } from '../shared/list-params';
import { Pagination } from '../shared/pagination';
import { Icon } from '../shared/icon';
import { PageHeader } from '../shared/page-header';
import { AdvertiserDialog } from './advertiser-dialog';
import { AdvertisingTabs } from './advertising-tabs';

@Component({
  selector: 'app-advertiser-list-page',
  imports: [Icon, PageHeader, AdvertiserDialog, AdvertisingTabs, Pagination, RouterLink],
  templateUrl: './advertiser-list-page.html',
  styleUrls: ['../shared/list.css', '../references/reference-list.css'],
})
export class AdvertiserListPage {
  readonly q = input<string>();
  readonly page = input<string>();

  private readonly router = inject(Router);
  private readonly flash = inject(Flash);

  protected readonly items = httpResource<Page<Advertiser>>(() => ({
    url: ADVERTISERS_URL,
    params: withoutEmpty({ q: this.q(), sort: 'name', page: pageIndex(this.page()) }),
  }));
  protected readonly loadError = computed(() => {
    const error = this.items.error();
    return error ? toApiError(error) : null;
  });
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
