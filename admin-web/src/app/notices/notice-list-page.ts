import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, linkedSignal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { toApiError } from '../core/api-error';
import { NOTICE_STATUSES, NOTICE_TYPES, Notice, Page } from '../core/models';
import { NOTICES_URL } from '../core/notices';
import { References } from '../core/references';
import { pageIndex, withoutEmpty } from '../shared/list-params';
import { Pagination } from '../shared/pagination';
import { STATUS_LABELS, TYPE_LABELS } from './labels';
import { StatusBadge } from './status-badge';

const DEFAULT_SORT = 'updatedAt,desc';
const COLLECTED: Record<string, boolean | undefined> = { collecte: true, saisie: false };

/** Liste filtrable. Les filtres vivent dans l'adresse : retour arrière, favoris et partage fonctionnent. */
@Component({
  selector: 'app-notice-list-page',
  imports: [DatePipe, Pagination, RouterLink, StatusBadge],
  templateUrl: './notice-list-page.html',
  styleUrls: ['../shared/list.css', '../shared/tabs.css', './notice-list-page.css'],
})
export class NoticeListPage {
  readonly q = input<string>();
  readonly status = input<string>();
  readonly country = input<string>();
  readonly category = input<string>();
  readonly type = input<string>();
  readonly origine = input<string>();
  readonly tri = input<string>();
  /** À partir de 1 dans l'adresse, de 0 dans l'API. */
  readonly page = input<string>();

  protected readonly references = inject(References);
  private readonly router = inject(Router);

  protected readonly statusTabs = [
    { value: undefined, label: 'Tous' },
    ...NOTICE_STATUSES.map((value) => ({ value, label: STATUS_LABELS[value] })),
  ];
  protected readonly types = NOTICE_TYPES.map((value) => ({ value, label: TYPE_LABELS[value] }));
  protected readonly origins = [
    { value: 'collecte', label: 'Collecte' },
    { value: 'saisie', label: 'Saisie manuelle' },
  ];
  protected readonly sorts = [
    { value: DEFAULT_SORT, label: 'Modifiés récemment' },
    { value: 'createdAt,desc', label: 'Créés récemment' },
    { value: 'deadline,asc', label: 'Date limite la plus proche' },
    { value: 'title,asc', label: 'Titre (A à Z)' },
  ];
  protected readonly sort = computed(() => this.tri() ?? DEFAULT_SORT);
  protected readonly filtered = computed(
    () =>
      !!(
        this.q() ||
        this.status() ||
        this.country() ||
        this.category() ||
        this.type() ||
        this.origine()
      ),
  );

  protected readonly notices = httpResource<Page<Notice>>(() => ({
    url: NOTICES_URL,
    params: withoutEmpty({
      q: this.q(),
      status: this.status(),
      country: this.country(),
      category: this.category(),
      type: this.type(),
      collected: COLLECTED[this.origine() ?? ''],
      sort: this.sort(),
      page: pageIndex(this.page()),
    }),
  }));
  /** Garde la page précédente à l'écran pendant le chargement de la suivante. */
  protected readonly shown = linkedSignal<Page<Notice> | undefined, Page<Notice> | undefined>({
    source: () => (this.notices.hasValue() ? this.notices.value() : undefined),
    computation: (loaded, previous) => loaded ?? previous?.value,
  });
  protected readonly error = computed(() => {
    const error = this.notices.error();
    return error ? toApiError(error) : null;
  });

  /** Tout changement de filtre ramène à la première page. */
  protected filter(params: Record<string, string>): void {
    const queryParams = Object.fromEntries(
      Object.entries(params).map(([name, value]) => [name, value.trim() || null]),
    );
    void this.router.navigate(['/avis'], {
      queryParams: { ...queryParams, page: null },
      queryParamsHandling: 'merge',
    });
  }
}
