import { httpResource } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { DEPOSIT_TABS, METHOD_LABELS } from '../commercial/labels';
import { MethodBadge } from '../commercial/method-badge';
import { toApiError } from '../core/api-error';
import { DEPOSIT_ACCOUNTS_URL, Deposits } from '../core/deposits';
import { Flash } from '../core/flash';
import { DepositAccount } from '../core/models';
import { Session } from '../core/session';
import { Icon } from '../shared/icon';
import { PageHeader } from '../shared/page-header';
import { SectionTabs } from '../shared/section-tabs';
import { DepositAccountDialog } from './deposit-account-dialog';

/** Numéros où les candidats envoient leur paiement. Seul un super administrateur les change. */
@Component({
  selector: 'app-deposit-account-page',
  imports: [DepositAccountDialog, Icon, MethodBadge, PageHeader, SectionTabs],
  template: `
    <app-page-header
      icon="device-mobile"
      heading="Numéros de dépôt"
      subtitle="Montrés aux candidats qui achètent Premium. Sans numéro, le dépôt direct n’est pas proposé."
    >
      @if (editable()) {
        <button type="button" class="button danger" (click)="creating.set(true)">
          <app-icon name="plus" />Ajouter un numéro
        </button>
      }
    </app-page-header>
    <app-section-tabs label="Dépôts directs" [tabs]="sections" />
    @if (loadError(); as failure) {
      <div class="alert" role="alert">
        {{ failure.message }}
        <button type="button" class="button quiet" (click)="accounts.reload()">Réessayer</button>
      </div>
    } @else if (accounts.hasValue()) {
      @if (accounts.value().length) {
        <div class="list">
          <table>
            <thead>
              <tr>
                <th scope="col">Pays</th>
                <th scope="col">Opérateur</th>
                <th scope="col">Numéro</th>
                <th scope="col">Titulaire</th>
                <th scope="col">Code USSD</th>
                <th scope="col">Statut</th>
                @if (editable()) {
                  <th scope="col">Actions</th>
                }
              </tr>
            </thead>
            <tbody>
              @for (item of accounts.value(); track item.id) {
                <tr>
                  <td data-label="Pays">{{ item.countryName }}</td>
                  <td data-label="Opérateur"><app-method-badge [method]="item.method" /></td>
                  <td data-label="Numéro" class="date">
                    <strong>{{ item.number }}</strong>
                  </td>
                  <td data-label="Titulaire">{{ item.holderName }}</td>
                  <td data-label="Code USSD">{{ item.ussdCode ?? '–' }}</td>
                  <td data-label="Statut">
                    @if (item.open) {
                      <span class="badge tone-green">Proposé</span>
                    } @else if (item.active) {
                      <span
                        class="badge tone-gold"
                        title="Pays non couvert ou opérateur désactivé dans les paramètres généraux"
                        >Bloqué par les paramètres</span
                      >
                    } @else {
                      <span class="badge tone-grey">Retiré</span>
                    }
                  </td>
                  @if (editable()) {
                    <td class="actions">
                      <button
                        type="button"
                        class="icon-button"
                        title="Modifier"
                        [attr.aria-label]="'Modifier ' + nameOf(item)"
                        (click)="editing.set(item)"
                      >
                        <app-icon name="pencil" />
                      </button>
                      <button
                        type="button"
                        class="icon-button"
                        [class.danger]="item.active"
                        [title]="item.active ? 'Retirer' : 'Proposer de nouveau'"
                        [attr.aria-label]="
                          (item.active ? 'Retirer ' : 'Proposer de nouveau ') + nameOf(item)
                        "
                        [disabled]="pending()"
                        (click)="setActive(item, !item.active)"
                      >
                        <app-icon [name]="item.active ? 'circle-x' : 'circle-check'" />
                      </button>
                    </td>
                  }
                </tr>
              }
            </tbody>
          </table>
        </div>
      } @else {
        <p class="card empty">
          Aucun numéro : les candidats ne peuvent pas encore payer par dépôt.
        </p>
      }
    } @else {
      <p class="muted" role="status">Chargement…</p>
    }
    @if (creating()) {
      <app-deposit-account-dialog (saved)="onSaved($event)" (closed)="closeForm()" />
    } @else if (editing(); as account) {
      <app-deposit-account-dialog
        [account]="account"
        (saved)="onSaved($event)"
        (closed)="closeForm()"
      />
    }
  `,
  styleUrls: ['../shared/list.css', '../commercial/panels.css'],
})
export class DepositAccountPage {
  private readonly deposits = inject(Deposits);
  private readonly flash = inject(Flash);

  protected readonly sections = DEPOSIT_TABS;
  /** Changer un numéro détourne l'argent reçu. */
  protected readonly editable = inject(Session).canManageAccounts;
  protected readonly accounts = httpResource<DepositAccount[]>(() => DEPOSIT_ACCOUNTS_URL);
  protected readonly loadError = computed(() => {
    const error = this.accounts.error();
    return error ? toApiError(error) : null;
  });
  protected readonly creating = signal(false);
  protected readonly editing = signal<DepositAccount | null>(null);
  protected readonly pending = signal(false);

  protected nameOf({ method, countryName }: DepositAccount): string {
    return `${METHOD_LABELS[method]}, ${countryName}`;
  }

  protected onSaved(account: DepositAccount): void {
    this.flash.success(`Numéro ${this.nameOf(account)} enregistré.`);
    this.closeForm();
    this.accounts.reload();
  }

  protected closeForm(): void {
    this.creating.set(false);
    this.editing.set(null);
  }

  /** Sans confirmation : les demandes commencées gardent leur numéro, et l'action s'annule aussitôt. */
  protected async setActive(account: DepositAccount, active: boolean): Promise<void> {
    this.pending.set(true);
    const { countryCode, method, number, holderName, ussdCode } = account;
    try {
      await firstValueFrom(
        this.deposits.saveAccount(
          { countryCode, method, number, holderName, ussdCode, active },
          account.id,
        ),
      );
      this.flash.success(
        `${this.nameOf(account)} : numéro ${active ? 'de nouveau proposé' : 'retiré'}.`,
      );
      this.accounts.reload();
    } catch (error) {
      this.flash.error(toApiError(error).message);
    } finally {
      this.pending.set(false);
    }
  }
}
