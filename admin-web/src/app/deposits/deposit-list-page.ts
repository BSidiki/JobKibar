import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { DEPOSIT_TABS, DEPOSIT_VIEWS } from '../commercial/labels';
import { MethodBadge } from '../commercial/method-badge';
import { toApiError } from '../core/api-error';
import { DEPOSITS_URL } from '../core/deposits';
import { Flash } from '../core/flash';
import { DEPOSIT_STATUSES, Deposit, Page } from '../core/models';
import { Icon } from '../shared/icon';
import { pageIndex, withoutEmpty } from '../shared/list-params';
import { MoneyPipe } from '../shared/money';
import { PageHeader } from '../shared/page-header';
import { Pagination } from '../shared/pagination';
import { SectionTabs } from '../shared/section-tabs';
import { DepositDialog } from './deposit-dialog';

/** Dépôts déclarés par les candidats. Les plus anciens à vérifier viennent d'abord. */
@Component({
  selector: 'app-deposit-list-page',
  imports: [
    DatePipe,
    DepositDialog,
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
      icon="clipboard-list"
      heading="Dépôts Premium"
      subtitle="Comparez chaque dépôt à votre relevé Orange Money, Wave ou autre, puis validez-le pour ouvrir Premium."
    >
      <form class="search" role="search" (submit)="$event.preventDefault(); search(field.value)">
        <app-icon name="search" />
        <input
          #field
          id="q"
          type="search"
          maxlength="100"
          aria-label="Rechercher un dépôt"
          placeholder="Transaction, téléphone, nom…"
          [value]="q() ?? ''"
        />
      </form>
    </app-page-header>
    <app-section-tabs label="Dépôts directs" [tabs]="sections" />
    <nav class="tabs" aria-label="Filtrer par état">
      @for (tab of tabs; track tab.value) {
        <a
          routerLink="/depots"
          [queryParams]="{ etat: tab.value, q: q() }"
          [class.current]="state() === tab.value"
          [attr.aria-current]="state() === tab.value ? 'page' : null"
          >{{ tab.label }}</a
        >
      }
    </nav>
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
                <th scope="col">Transaction</th>
                <th scope="col">Candidat</th>
                <th scope="col">Opérateur</th>
                <th scope="col">Montant</th>
                <th scope="col">Formule</th>
                <th scope="col">Déclaré le</th>
                <th scope="col">{{ state() === 'A_VERIFIER' ? 'Action' : 'Décision' }}</th>
              </tr>
            </thead>
            <tbody>
              @for (item of result.content; track item.id) {
                <tr>
                  <td data-label="Transaction" class="transaction">
                    <strong>{{ item.transactionId }}</strong>
                    <span class="muted">{{ item.reference }}</span>
                  </td>
                  <td data-label="Candidat" class="transaction">
                    {{ item.buyerName ?? item.buyerEmail ?? 'Compte supprimé' }}
                    <span class="muted">{{ item.senderPhone }}</span>
                  </td>
                  <td data-label="Opérateur"><app-method-badge [method]="item.method" /></td>
                  <td data-label="Montant" class="date">{{ item.amount | money }}</td>
                  <td data-label="Formule" class="date">{{ item.plan ?? '–' }}</td>
                  <td data-label="Déclaré le" class="date">
                    {{ item.declaredAt | date: 'd MMM y, HH:mm' }}
                  </td>
                  <td>
                    @if (item.status === 'A_VERIFIER') {
                      <button
                        type="button"
                        class="button primary"
                        [attr.aria-label]="'Vérifier ' + item.transactionId"
                        (click)="checking.set(item)"
                      >
                        Vérifier
                      </button>
                    } @else {
                      <span [class]="'badge tone-' + views[item.status].tone">{{
                        views[item.status].label
                      }}</span>
                      <span class="muted decision">
                        {{ item.decidedBy }}, {{ item.decidedAt | date: 'd MMM y, HH:mm' }}
                        @if (item.refusalReason) {
                          <br />{{ item.refusalReason }}
                        }
                      </span>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        <app-pagination [page]="result" />
      } @else {
        <p class="card empty">
          {{
            state() === 'A_VERIFIER' && !q()
              ? 'Aucun dépôt à vérifier.'
              : 'Aucun dépôt ne correspond.'
          }}
        </p>
      }
    } @else {
      <p class="muted" role="status">Chargement…</p>
    }
    @if (checking(); as deposit) {
      <app-deposit-dialog
        [deposit]="deposit"
        (decided)="onDecided($event)"
        (closed)="checking.set(null)"
      />
    }
  `,
  styleUrls: ['../shared/list.css', '../shared/tabs.css', '../commercial/search.css'],
  styles: `
    .transaction {
      overflow-wrap: anywhere;
    }
    .transaction .muted,
    .decision {
      display: block;
      font-size: 0.875rem;
    }
  `,
})
export class DepositListPage {
  readonly q = input<string>();
  readonly etat = input<string>();
  /** À partir de 1 dans l'adresse, de 0 dans l'API. */
  readonly page = input<string>();

  private readonly router = inject(Router);
  private readonly flash = inject(Flash);
  protected readonly sections = DEPOSIT_TABS;
  protected readonly views = DEPOSIT_VIEWS;
  protected readonly tabs = DEPOSIT_STATUSES.map((value) => ({
    value,
    label: DEPOSIT_VIEWS[value].tab,
  }));
  protected readonly checking = signal<Deposit | null>(null);
  protected readonly state = computed(
    () => DEPOSIT_STATUSES.find((value) => value === this.etat()) ?? 'A_VERIFIER',
  );
  protected readonly items = httpResource<Page<Deposit>>(() => ({
    url: DEPOSITS_URL,
    params: withoutEmpty({ q: this.q(), status: this.state(), page: pageIndex(this.page()) }),
  }));
  protected readonly error = computed(() => {
    const error = this.items.error();
    return error ? toApiError(error) : null;
  });

  protected search(text: string): void {
    void this.router.navigate([], {
      queryParams: { q: text.trim() || null, page: null },
      queryParamsHandling: 'merge',
    });
  }

  protected onDecided(validated: boolean): void {
    this.flash.success(
      validated
        ? 'Dépôt validé : Premium est ouvert.'
        : 'Dépôt refusé. Le candidat en est informé.',
    );
    this.checking.set(null);
    this.items.reload();
  }
}
