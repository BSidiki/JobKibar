import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, linkedSignal, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { ACCOUNTS_URL } from '../core/accounts';
import { toApiError } from '../core/api-error';
import { Account, Page, ROLES, TemporaryPassword } from '../core/models';
import { ActiveBadge } from '../shared/active-badge';
import { pageIndex, withoutEmpty } from '../shared/list-params';
import { Pagination } from '../shared/pagination';
import { Icon } from '../shared/icon';
import { PageHeader } from '../shared/page-header';
import { AccountDialog } from './account-dialog';
import { ROLE_LABELS, temporaryPasswordExpired } from './labels';
import { RoleBadge } from './role-badge';
import { TemporaryPasswordDialog } from './temporary-password-dialog';

const ACTIVE: Record<string, boolean> = { actif: true, desactive: false };

/** Comptes administrateurs. Les filtres vivent dans l'adresse. */
@Component({
  selector: 'app-account-list-page',
  imports: [
    Icon,
    PageHeader,
    AccountDialog,
    ActiveBadge,
    DatePipe,
    Pagination,
    RoleBadge,
    RouterLink,
    TemporaryPasswordDialog,
  ],
  templateUrl: './account-list-page.html',
  styleUrls: [
    '../shared/list.css',
    '../commercial/search.css',
    '../shared/list-tools.css',
    './account-list-page.css',
  ],
})
export class AccountListPage {
  readonly q = input<string>();
  readonly role = input<string>();
  readonly etat = input<string>();
  /** À partir de 1 dans l'adresse, de 0 dans l'API. */
  readonly page = input<string>();

  private readonly router = inject(Router);

  protected readonly roles = ROLES;
  protected readonly roleLabels = ROLE_LABELS;
  protected readonly expired = temporaryPasswordExpired;
  protected readonly filtered = computed(() => !!(this.q() || this.role() || this.etat()));
  protected readonly items = httpResource<Page<Account>>(() => ({
    url: ACCOUNTS_URL,
    params: withoutEmpty({
      q: this.q(),
      role: this.role(),
      active: ACTIVE[this.etat() ?? ''],
      sort: 'fullName',
      page: pageIndex(this.page()),
    }),
  }));
  /** Garde la page précédente à l'écran pendant le chargement de la suivante. */
  protected readonly shown = linkedSignal<Page<Account> | undefined, Page<Account> | undefined>({
    source: () => (this.items.hasValue() ? this.items.value() : undefined),
    computation: (loaded, previous) => loaded ?? previous?.value,
  });
  protected readonly loadError = computed(() => {
    const error = this.items.error();
    return error ? toApiError(error) : null;
  });
  protected readonly creating = signal(false);
  protected readonly issued = signal<TemporaryPassword | null>(null);

  /** Tout changement de filtre ramène à la première page. */
  protected filter(params: Record<string, string>): void {
    const queryParams = Object.fromEntries(
      Object.entries(params).map(([name, value]) => [name, value.trim() || null]),
    );
    void this.router.navigate([], {
      queryParams: { ...queryParams, page: null },
      queryParamsHandling: 'merge',
    });
  }

  protected onCreated(issued: TemporaryPassword): void {
    this.creating.set(false);
    this.issued.set(issued);
    this.items.reload();
  }
}
