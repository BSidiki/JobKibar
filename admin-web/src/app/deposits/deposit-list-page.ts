import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { DEPOSIT_TABS, DEPOSIT_VIEWS } from '../commercial/labels';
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
import { DepositPanel } from './deposit-panel';

/** Dépôts déclarés par les candidats. Les plus anciens à vérifier viennent d'abord. */
@Component({
  selector: 'app-deposit-list-page',
  imports: [DepositPanel, Icon, MoneyPipe, PageHeader, Pagination, RouterLink, SectionTabs],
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
        <div class="split">
          <section class="card" aria-labelledby="list-title">
            <h2 id="list-title">
              Paiements ({{ views[state()].tab.toLowerCase() }})
              <span [class]="'badge tone-' + views[state()].tone">{{ result.totalElements }}</span>
            </h2>
            <table>
              <thead>
                <tr>
                  <th scope="col">Référence</th>
                  <th scope="col">Utilisateur</th>
                  <th scope="col">Montant</th>
                  <th scope="col">Statut</th>
                </tr>
              </thead>
              <tbody>
                @for (item of result.content; track item.id) {
                  <tr [class.selected]="item === selected()" (click)="choose(item)">
                    <td>
                      <button
                        type="button"
                        [attr.aria-current]="item === selected() ? 'true' : null"
                        (click)="choose(item); $event.stopPropagation()"
                      >
                        {{ item.reference }}
                      </button>
                    </td>
                    <td>{{ item.buyerName ?? item.buyerEmail ?? 'Compte supprimé' }}</td>
                    <td class="amount">{{ item.amount | money }}</td>
                    <td>
                      <span [class]="'badge tone-' + views[item.status].tone">{{
                        views[item.status].label
                      }}</span>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
            <app-pagination [page]="result" />
          </section>
          @for (deposit of selection(); track deposit.id) {
            <app-deposit-panel [deposit]="deposit" (decided)="onDecided($event)" />
          }
        </div>
      } @else {
        <p class="card empty">
          {{
            state() === 'A_VERIFIER' && !q()
              ? 'Aucun paiement en attente.'
              : 'Aucun paiement ne correspond.'
          }}
        </p>
      }
    } @else {
      <p class="muted" role="status">Chargement…</p>
    }
  `,
  styleUrls: ['../shared/list.css', '../shared/tabs.css', '../commercial/search.css'],
  styles: `
    .split {
      display: grid;
      grid-template-columns: minmax(0, 1.25fr) minmax(19rem, 1fr);
      gap: 1rem;
      align-items: start;
    }
    section {
      padding: 1rem;
    }
    h2 {
      display: flex;
      justify-content: space-between;
      margin: 0 0 0.75rem;
      font-size: 1.15rem;
    }
    table {
      width: 100%;
    }
    tbody tr {
      cursor: pointer;
    }
    tbody tr.selected {
      background: #fff3bf;
    }
    td button {
      padding: 0;
      color: inherit;
      font: inherit;
      font-weight: 600;
      text-align: left;
      background: none;
      border: 0;
      cursor: pointer;
      overflow-wrap: anywhere;
    }
    .amount {
      white-space: nowrap;
    }
    @media (max-width: 68rem) {
      .split {
        grid-template-columns: minmax(0, 1fr);
      }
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
  protected readonly state = computed(
    () => DEPOSIT_STATUSES.find((value) => value === this.etat()) ?? 'A_VERIFIER',
  );
  protected readonly items = httpResource<Page<Deposit>>(() => ({
    url: DEPOSITS_URL,
    params: withoutEmpty({ q: this.q(), status: this.state(), page: pageIndex(this.page()) }),
  }));
  private readonly chosen = signal<string | null>(null);
  /** Demande examinée : celle choisie, sinon la première. */
  protected readonly selected = computed(() => {
    const content = this.items.hasValue() ? this.items.value().content : [];
    return content.find(({ id }) => id === this.chosen()) ?? content[0];
  });
  /** Une liste d'un élément : le panneau repart de zéro quand la demande change. */
  protected readonly selection = computed(() => {
    const deposit = this.selected();
    return deposit ? [deposit] : [];
  });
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

  protected choose(deposit: Deposit): void {
    this.chosen.set(deposit.id);
  }

  protected onDecided(validated: boolean): void {
    this.flash.success(
      validated
        ? 'Paiement validé : l’abonnement est activé.'
        : 'Demande rejetée. Le candidat en est informé.',
    );
    this.items.reload();
  }
}
