import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { toApiError } from '../core/api-error';
import { SUBSCRIPTIONS_URL } from '../core/commercial';
import { Page, SUBSCRIPTION_STATES, Subscription } from '../core/models';
import { Icon } from '../shared/icon';
import { pageIndex, withoutEmpty } from '../shared/list-params';
import { PageHeader } from '../shared/page-header';
import { Pagination } from '../shared/pagination';
import { SectionTabs } from '../shared/section-tabs';
import { COMMERCIAL_TABS, SUBSCRIPTION_VIEWS } from './labels';

/** Abonnés Premium et historique des achats. Consultation seulement : un abonnement s'ouvre par un paiement confirmé. */
@Component({
  selector: 'app-subscription-list-page',
  imports: [DatePipe, Icon, PageHeader, Pagination, RouterLink, SectionTabs],
  template: `
    <app-page-header
      icon="crown"
      heading="Gestion des abonnements Premium"
      subtitle="Consultez les abonnés, leur formule et leurs renouvellements."
    >
      <form class="search" role="search" (submit)="$event.preventDefault(); search(field.value)">
        <app-icon name="search" />
        <input
          #field
          id="q"
          type="search"
          maxlength="100"
          aria-label="Rechercher un abonné"
          placeholder="Nom, téléphone, e-mail…"
          [value]="q() ?? ''"
        />
      </form>
      <a class="button primary" routerLink="/formules"
        ><app-icon name="crown" />Formules et tarifs</a
      >
    </app-page-header>
    <app-section-tabs label="Administration commerciale" [tabs]="sections" />
    <nav class="tabs" aria-label="Filtrer par état">
      @for (tab of tabs; track tab.label) {
        <a
          routerLink="/abonnements"
          [queryParams]="{ etat: tab.value, q: q() }"
          [class.current]="(etat() ?? 'ACTIF') === tab.state"
          [attr.aria-current]="(etat() ?? 'ACTIF') === tab.state ? 'page' : null"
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
                <th scope="col">Abonné</th>
                <th scope="col">Téléphone</th>
                <th scope="col">Formule</th>
                <th scope="col">Début</th>
                <th scope="col">Fin</th>
                <th scope="col">Statut</th>
                <th scope="col">Actions</th>
              </tr>
            </thead>
            <tbody>
              @for (item of result.content; track item.id) {
                <tr>
                  <td class="title">
                    <strong>{{ item.subscriberName ?? 'Nom non donné' }}</strong>
                    <span class="muted">{{ item.subscriberEmail }}</span>
                  </td>
                  <td data-label="Téléphone" class="date">{{ item.subscriberPhone ?? '–' }}</td>
                  <td data-label="Formule">Premium ({{ item.plan }})</td>
                  <td data-label="Début" class="date">
                    {{ (item.startsAt | date: 'd MMM y') ?? '–' }}
                  </td>
                  <td data-label="Fin" class="date">
                    {{ (item.endsAt | date: 'd MMM y') ?? '–' }}
                  </td>
                  <td data-label="Statut">
                    <span [class]="'badge tone-' + views[item.state].tone">{{
                      views[item.state].label
                    }}</span>
                  </td>
                  <td>
                    <a
                      class="icon-button"
                      title="Voir le paiement"
                      routerLink="/paiements"
                      [queryParams]="{ q: item.paymentReference }"
                      [attr.aria-label]="'Voir le paiement ' + item.paymentReference"
                      ><app-icon name="eye"
                    /></a>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
        <app-pagination [page]="result" />
      } @else {
        <p class="card empty">
          {{ q() ? 'Aucun abonnement ne correspond.' : 'Aucun abonnement ici.' }}
        </p>
      }
    } @else {
      <p class="muted" role="status">Chargement…</p>
    }
  `,
  styleUrls: ['../shared/list.css', '../shared/tabs.css', './search.css'],
  styles: `
    .title {
      width: 32%;
    }
  `,
})
export class SubscriptionListPage {
  readonly q = input<string>();
  /** `TOUS` pour l'historique complet ; à défaut, les abonnés en cours. */
  readonly etat = input<string>();
  /** À partir de 1 dans l'adresse, de 0 dans l'API. */
  readonly page = input<string>();

  private readonly router = inject(Router);
  protected readonly sections = COMMERCIAL_TABS;
  protected readonly views = SUBSCRIPTION_VIEWS;
  protected readonly tabs = [
    ...SUBSCRIPTION_STATES.map((state) => ({
      state: state as string,
      value: state === 'ACTIF' ? undefined : state,
      label: SUBSCRIPTION_VIEWS[state].tab,
    })),
    { state: 'TOUS', value: 'TOUS', label: 'Historique' },
  ];
  protected readonly items = httpResource<Page<Subscription>>(() => {
    const state = this.etat() ?? 'ACTIF';
    return {
      url: SUBSCRIPTIONS_URL,
      params: withoutEmpty({
        q: this.q(),
        state: state === 'TOUS' ? undefined : state,
        page: pageIndex(this.page()),
      }),
    };
  });
  protected readonly error = computed(() => {
    const error = this.items.error();
    return error ? toApiError(error) : null;
  });

  protected search(q: string): void {
    void this.router.navigate([], {
      queryParams: { q: q.trim() || null, page: null },
      queryParamsHandling: 'merge',
    });
  }
}
