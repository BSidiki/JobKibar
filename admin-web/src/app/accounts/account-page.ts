import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Observable, firstValueFrom } from 'rxjs';
import { ACCOUNTS_URL, Accounts } from '../core/accounts';
import { toApiError } from '../core/api-error';
import { Flash } from '../core/flash';
import { Account, AccountEvent, Page, TemporaryPassword } from '../core/models';
import { Session } from '../core/session';
import { ActiveBadge } from '../shared/active-badge';
import { ConfirmDialog } from '../shared/confirm-dialog';
import { PageHeader } from '../shared/page-header';
import { AccountDialog } from './account-dialog';
import { eventLabel, temporaryPasswordExpired } from './labels';
import { RoleBadge } from './role-badge';
import { TemporaryPasswordDialog } from './temporary-password-dialog';

@Component({
  selector: 'app-account-page',
  imports: [
    PageHeader,
    AccountDialog,
    ActiveBadge,
    ConfirmDialog,
    DatePipe,
    RoleBadge,
    RouterLink,
    TemporaryPasswordDialog,
  ],
  templateUrl: './account-page.html',
  styleUrl: './account-page.css',
})
export class AccountPage {
  readonly id = input.required<string>();

  private readonly accounts = inject(Accounts);
  private readonly session = inject(Session);
  private readonly flash = inject(Flash);

  protected readonly account = httpResource<Account>(() => `${ACCOUNTS_URL}/${this.id()}`);
  protected readonly history = httpResource<Page<AccountEvent>>(() => ({
    url: `${ACCOUNTS_URL}/${this.id()}/history`,
    params: { size: 100 },
  }));
  protected readonly loadError = computed(() => {
    const error = this.account.error();
    return error ? toApiError(error) : null;
  });
  protected readonly own = computed(() => this.id() === this.session.user()?.id);
  protected readonly eventLabel = eventLabel;
  protected readonly expired = temporaryPasswordExpired;

  protected readonly dialog = signal<'edit' | 'deactivate' | 'reset' | null>(null);
  protected readonly issued = signal<TemporaryPassword | null>(null);
  protected readonly pending = signal(false);
  protected readonly actionError = signal<string | null>(null);

  protected open(dialog: 'edit' | 'deactivate' | 'reset'): void {
    this.actionError.set(null);
    this.dialog.set(dialog);
  }

  protected onUpdated(account: Account): void {
    this.show(account);
    this.flash.success('Modification enregistrée.');
    const token = this.session.accessToken();
    if (this.own() && token) {
      // Le nom affiché dans l'en-tête vient des jetons.
      this.session.refresh(token).catch(() => undefined);
    }
  }

  protected async setActive(active: boolean): Promise<void> {
    const account = await this.run(this.accounts.setActive(this.id(), active));
    if (account) {
      this.show(account);
      this.flash.success(active ? 'Compte réactivé.' : 'Compte désactivé. Son accès est coupé.');
    }
  }

  protected async resetPassword(): Promise<void> {
    const issued = await this.run(this.accounts.resetPassword(this.id()));
    if (issued) {
      this.show(issued.user);
      this.issued.set(issued);
    }
  }

  private show(account: Account): void {
    this.dialog.set(null);
    this.account.set(account);
    this.history.reload();
  }

  /** Renvoie null si l'action a échoué ; le message est affiché dans la fenêtre ouverte, sinon en haut de page. */
  private async run<T>(action: Observable<T>): Promise<T | null> {
    if (this.pending()) {
      return null;
    }
    this.pending.set(true);
    this.actionError.set(null);
    try {
      return await firstValueFrom(action);
    } catch (error) {
      const { message } = toApiError(error);
      if (this.dialog()) {
        this.actionError.set(message);
      } else {
        this.flash.error(message);
      }
      return null;
    } finally {
      this.pending.set(false);
    }
  }
}
