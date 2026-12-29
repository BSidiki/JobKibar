import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, linkedSignal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { toApiError } from '../core/api-error';
import { CollectionReport } from '../core/collection';
import { NOTICE_TYPES, Notice, Page } from '../core/models';
import { NOTICES_URL } from '../core/notices';
import { References } from '../core/references';
import { FIELD_LABELS, TYPE_LABELS } from '../notices/labels';
import { Flag } from '../shared/flag';
import { Icon } from '../shared/icon';
import { pageIndex, withoutEmpty } from '../shared/list-params';
import { PageHeader } from '../shared/page-header';
import { Pagination } from '../shared/pagination';
import { stageBadge } from './stages';

const STEPS = [
  { value: undefined, label: 'Extraction', status: 'BROUILLON' },
  { value: 'verification', label: 'Vérification', status: 'A_VERIFIER' },
  { value: 'validation', label: 'Validation', status: 'VALIDE' },
] as const;

/** Contrôle humain des avis collectés, étape par étape. Rien n'est publié sans validation. */
@Component({
  selector: 'app-verification-page',
  imports: [DatePipe, Flag, Icon, PageHeader, Pagination, RouterLink],
  template: `
    <app-page-header
      icon="shield-check"
      heading="Vérification d’un avis"
      subtitle="Chaque avis collecté est relu, comparé avec sa source, puis validé par un administrateur."
    />
    <nav class="tabs" aria-label="Étape">
      @for (step of steps(); track step.label) {
        <a
          routerLink="/collecte/verification"
          [queryParams]="{ etape: step.value }"
          [class.current]="etape() === step.value"
          [attr.aria-current]="etape() === step.value ? 'page' : null"
          >{{ $index + 1 }}. {{ step.label
          }}{{ step.count === undefined ? '' : ' (' + step.count + ')' }}</a
        >
      }
    </nav>
    <div class="filters">
      <div class="field">
        <label for="type">Type d’opportunité</label>
        <select id="type" #typeField (change)="filter({ type: typeField.value })">
          <option value="">Tous</option>
          @for (item of types; track item.value) {
            <option [value]="item.value" [selected]="item.value === type()">
              {{ item.label }}
            </option>
          }
        </select>
      </div>
      <div class="field">
        <label for="country">Pays</label>
        <select id="country" #countryField (change)="filter({ country: countryField.value })">
          <option value="">Tous</option>
          @for (item of references.countries(); track item.id) {
            <option [value]="item.code" [selected]="item.code === country()">
              {{ item.nameFr }}
            </option>
          }
        </select>
      </div>
    </div>
    @if (error(); as failure) {
      <div class="alert" role="alert">
        {{ failure.message }}
        <button type="button" class="button quiet" (click)="notices.reload()">Réessayer</button>
      </div>
    } @else if (shown(); as result) {
      @if (result.content.length) {
        <div class="list" [class.loading]="notices.isLoading()">
          <table>
            <thead>
              <tr>
                <th scope="col">Titre / Source</th>
                <th scope="col">Pays</th>
                <th scope="col">Décision</th>
                <th scope="col">Détecté le</th>
                <th scope="col">Date limite</th>
                <th scope="col">Actions</th>
              </tr>
            </thead>
            <tbody>
              @for (notice of result.content; track notice.id) {
                @let badge = stageBadge(notice);
                <tr>
                  <td class="title">
                    <a routerLink="/collecte/avis" [queryParams]="{ avis: notice.id }">{{
                      notice.title
                    }}</a>
                    <span class="muted">{{ notice.sourceName ?? 'Source à renseigner' }}</span>
                  </td>
                  <td data-label="Pays" class="date">
                    @if (notice.countryCode; as code) {
                      <app-flag [code]="code" /> {{ code }}
                    } @else {
                      –
                    }
                  </td>
                  <td data-label="Décision">
                    <span [class]="'badge tone-' + badge.tone">{{ badge.label }}</span>
                    @if (notice.missingFields.length) {
                      <div class="muted missing">Manque : {{ missing(notice) }}</div>
                    }
                  </td>
                  <td data-label="Détecté le" class="date">
                    {{ notice.collectedAt | date: 'd MMM y' }}
                  </td>
                  <td data-label="Date limite" class="date">
                    {{ (notice.deadline | date: 'd MMM y') ?? '–' }}
                  </td>
                  <td class="actions">
                    <a
                      class="icon-button"
                      title="Examiner"
                      routerLink="/collecte/avis"
                      [queryParams]="{ avis: notice.id }"
                      [attr.aria-label]="'Examiner ' + notice.title"
                      ><app-icon name="eye"
                    /></a>
                    @if (notice.status !== 'VALIDE') {
                      <a
                        class="icon-button"
                        title="Modifier"
                        [routerLink]="['/avis', notice.id, 'modifier']"
                        [attr.aria-label]="'Modifier ' + notice.title"
                        ><app-icon name="pencil"
                      /></a>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        <app-pagination [page]="result" />
      } @else {
        <p class="card empty">Aucun avis collecté à cette étape.</p>
      }
    } @else {
      <p class="muted" role="status">Chargement…</p>
    }
  `,
  styleUrls: ['../shared/list.css', '../shared/tabs.css'],
  styles: `
    .filters {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(14rem, 18rem));
      gap: 0.75rem 1rem;
      margin-bottom: 1rem;
    }
    .missing {
      font-size: 0.8125rem;
    }
    .actions {
      white-space: nowrap;
    }
    .icon-button + .icon-button {
      margin-left: 0.35rem;
    }
  `,
})
export class VerificationPage {
  readonly etape = input<string>();
  readonly type = input<string>();
  readonly country = input<string>();
  /** À partir de 1 dans l'adresse, de 0 dans l'API. */
  readonly page = input<string>();

  protected readonly references = inject(References);
  private readonly report = inject(CollectionReport);
  private readonly router = inject(Router);
  protected readonly stageBadge = stageBadge;
  protected readonly types = NOTICE_TYPES.map((value) => ({ value, label: TYPE_LABELS[value] }));

  protected readonly steps = computed(() => {
    const collected = this.report.overview()?.collected;
    const counts = collected && {
      BROUILLON: collected.toComplete + collected.toReview,
      A_VERIFIER: collected.inReview,
      VALIDE: collected.ready,
    };
    return STEPS.map((step) => ({ ...step, count: counts?.[step.status] }));
  });
  protected readonly notices = httpResource<Page<Notice>>(() => ({
    url: NOTICES_URL,
    params: withoutEmpty({
      collected: true,
      status: (STEPS.find(({ value }) => value === this.etape()) ?? STEPS[0]).status,
      type: this.type(),
      country: this.country(),
      sort: 'createdAt,desc',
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

  constructor() {
    this.report.refresh();
  }

  protected missing({ missingFields }: Notice): string {
    return missingFields.map((field) => FIELD_LABELS[field] ?? field).join(', ');
  }

  protected filter(params: Record<string, string>): void {
    void this.router.navigate([], {
      queryParams: {
        ...Object.fromEntries(Object.entries(params).map(([key, value]) => [key, value || null])),
        page: null,
      },
      queryParamsHandling: 'merge',
    });
  }
}
