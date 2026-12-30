import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { toApiError } from '../core/api-error';
import { Commercial, PAYMENTS_URL } from '../core/commercial';
import { Flash } from '../core/flash';
import { PAYMENT_METHODS, PAYMENT_STATUSES, Page, Payment } from '../core/models';
import { Icon } from '../shared/icon';
import { pageIndex, withoutEmpty } from '../shared/list-params';
import { MoneyPipe } from '../shared/money';
import { PageHeader } from '../shared/page-header';
import { Pagination } from '../shared/pagination';
import { saveFile } from '../shared/save-file';
import { SectionTabs } from '../shared/section-tabs';
import { COMMERCIAL_TABS, METHOD_LABELS, PAYMENT_VIEWS } from './labels';
import { MethodBadge } from './method-badge';
import { PERIODS, periodOf } from './period';

/** Paiements des candidats, en lecture seule. Un dépôt direct se valide sur sa propre page. */
@Component({
  selector: 'app-payment-list-page',
  imports: [
    DatePipe,
    Icon,
    MethodBadge,
    MoneyPipe,
    PageHeader,
    Pagination,
    RouterLink,
    SectionTabs,
  ],
  template: `
    <app-page-header
      icon="device-mobile"
      heading="Suivi des paiements Mobile Money"
      subtitle="Paiements en ligne confirmés par le prestataire, et dépôts directs que vous validez."
    >
      <a class="button primary" routerLink="/depots"
        ><app-icon name="clipboard-list" />Dépôts à vérifier</a
      >
      <button type="button" class="button outline" [disabled]="exporting()" (click)="export()">
        <app-icon name="download" />Exporter
      </button>
    </app-page-header>
    <app-section-tabs label="Administration commerciale" [tabs]="sections" />
    <div class="filters">
      <form
        class="search"
        role="search"
        (submit)="$event.preventDefault(); filter('q', field.value)"
      >
        <app-icon name="search" />
        <input
          #field
          id="q"
          type="search"
          maxlength="100"
          aria-label="Rechercher un paiement"
          placeholder="Référence, nom, e-mail…"
          [value]="q() ?? ''"
        />
      </form>
      @for (choice of choices(); track choice.name) {
        <div class="field">
          <label [for]="choice.name">{{ choice.label }}</label>
          <select [id]="choice.name" #select (change)="filter(choice.name, select.value)">
            @for (option of choice.options; track option.value) {
              <option [value]="option.value" [selected]="option.value === (choice.current ?? '')">
                {{ option.label }}
              </option>
            }
          </select>
        </div>
      }
    </div>
    @if (error(); as failure) {
      <div class="alert" role="alert">
        {{ failure.message }}
        <button type="button" class="button quiet" (click)="items.reload()">Réessayer</button>
      </div>
    } @else if (items.hasValue()) {
      @let result = items.value();
      @if (result.content.length) {
        <div class="list">
          <table>
            <thead>
              <tr>
                <th scope="col">Référence</th>
                <th scope="col">Abonné</th>
                <th scope="col">Opérateur</th>
                <th scope="col">Montant</th>
                <th scope="col">Formule</th>
                <th scope="col">Statut</th>
                <th scope="col">Date</th>
              </tr>
            </thead>
            <tbody>
              @for (item of result.content; track item.reference) {
                <tr>
                  <td data-label="Référence" class="reference">
                    {{ item.reference }}
                    @if (item.simulated) {
                      <span class="badge tone-grey" title="Aucun argent n’a circulé">Simulé</span>
                    }
                  </td>
                  <td class="title">
                    <strong>{{
                      item.buyerName ?? (item.buyerEmail ? 'Nom non donné' : 'Compte supprimé')
                    }}</strong>
                    <span class="muted">{{ item.buyerEmail }}</span>
                  </td>
                  <td data-label="Opérateur"><app-method-badge [method]="item.method" /></td>
                  <td data-label="Montant" class="date">{{ item.amount | money }}</td>
                  <td data-label="Formule" class="date">{{ item.plan ?? '–' }}</td>
                  <td data-label="Statut">
                    <span [class]="'badge tone-' + views[item.status].tone">{{
                      views[item.status].label
                    }}</span>
                  </td>
                  <td data-label="Date" class="date">
                    {{ item.createdAt | date: 'd MMM y, HH:mm' }}
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        <app-pagination [page]="result" />
      } @else {
        <p class="card empty">Aucun paiement ne correspond.</p>
      }
    } @else {
      <p class="muted" role="status">Chargement…</p>
    }
  `,
  styleUrls: ['../shared/list.css', './search.css'],
  styles: `
    .outline {
      color: var(--primary);
      border-color: var(--primary);
    }
    .filters {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 13rem), 1fr));
      align-items: end;
      gap: 0.75rem 1rem;
      margin-bottom: 1rem;
    }
    .title {
      width: auto;
      min-width: 13rem;
    }
    .reference {
      font-variant-numeric: tabular-nums;
    }
    @media (max-width: 48rem) {
      .title {
        min-width: 0;
      }
    }
  `,
})
export class PaymentListPage {
  readonly q = input<string>();
  readonly statut = input<string>();
  readonly moyen = input<string>();
  /** À défaut, tous les paiements. */
  readonly periode = input<string>();
  /** À partir de 1 dans l'adresse, de 0 dans l'API. */
  readonly page = input<string>();

  private readonly router = inject(Router);
  private readonly commercial = inject(Commercial);
  private readonly flash = inject(Flash);
  protected readonly sections = COMMERCIAL_TABS;
  protected readonly views = PAYMENT_VIEWS;
  protected readonly exporting = signal(false);

  protected readonly choices = computed(() => [
    {
      name: 'periode',
      label: 'Période',
      current: PERIODS.find(({ value }) => value === this.periode())?.value,
      options: [{ value: '', label: 'Toutes' }, ...PERIODS],
    },
    {
      name: 'moyen',
      label: 'Opérateur',
      current: this.moyen(),
      options: [
        { value: '', label: 'Tous' },
        ...PAYMENT_METHODS.map((value) => ({ value, label: METHOD_LABELS[value] })),
      ],
    },
    {
      name: 'statut',
      label: 'Statut',
      current: this.statut(),
      options: [
        { value: '', label: 'Tous' },
        ...PAYMENT_STATUSES.map((value) => ({ value, label: PAYMENT_VIEWS[value].label })),
      ],
    },
  ]);
  private readonly params = computed(() => {
    const known = PERIODS.some(({ value }) => value === this.periode());
    return withoutEmpty({
      q: this.q(),
      status: this.statut(),
      method: this.moyen(),
      ...(known ? periodOf(this.periode()) : {}),
    });
  });
  protected readonly items = httpResource<Page<Payment>>(() => ({
    url: PAYMENTS_URL,
    params: { ...this.params(), page: pageIndex(this.page()) },
  }));
  protected readonly error = computed(() => {
    const error = this.items.error();
    return error ? toApiError(error) : null;
  });

  protected filter(name: string, value: string): void {
    void this.router.navigate([], {
      queryParams: { [name]: value.trim() || null, page: null },
      queryParamsHandling: 'merge',
    });
  }

  /** Les mêmes filtres que la liste, sans nom ni adresse. */
  protected async export(): Promise<void> {
    this.exporting.set(true);
    try {
      const file = await firstValueFrom(this.commercial.exportPayments(this.params()));
      saveFile(file, 'paiements-jobkibar.csv');
      this.flash.success('Paiements exportés, sans nom ni adresse e-mail.');
    } catch (error) {
      this.flash.error(toApiError(error).message);
    } finally {
      this.exporting.set(false);
    }
  }
}
