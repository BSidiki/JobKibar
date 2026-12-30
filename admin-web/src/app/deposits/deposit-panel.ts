import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { DEPOSIT_VIEWS, METHOD_LABELS } from '../commercial/labels';
import { toApiError } from '../core/api-error';
import { Deposits } from '../core/deposits';
import { Deposit } from '../core/models';
import { ConfirmDialog } from '../shared/confirm-dialog';
import { Icon } from '../shared/icon';
import { Modal } from '../shared/modal';
import { MoneyPipe } from '../shared/money';

/** Demande choisie dans la liste : ce qu'il faut retrouver sur le relevé, la capture, puis la décision. */
@Component({
  selector: 'app-deposit-panel',
  imports: [ConfirmDialog, DatePipe, Icon, Modal, MoneyPipe],
  template: `
    @let item = deposit();
    <section class="card" aria-labelledby="deposit-title">
      <h2 id="deposit-title"><app-icon name="clipboard-list" />Détail de la demande</h2>
      <dl>
        <dt>Référence</dt>
        <dd>{{ item.reference }}</dd>
        <dt>Utilisateur</dt>
        <dd>
          {{ item.buyerName ?? item.buyerEmail ?? 'Compte supprimé' }}
          @if (item.senderPhone; as phone) {
            <span>({{ phone }})</span>
          }
        </dd>
        <dt>Formule</dt>
        <dd>{{ item.plan ? 'Premium (' + item.plan + ')' : '–' }}</dd>
        <dt>Montant</dt>
        <dd>{{ item.amount | money }}</dd>
        <dt>Opérateur</dt>
        <dd>{{ methods[item.method] }}, reçu sur {{ item.accountNumber }}</dd>
        <dt>Transaction</dt>
        <dd>{{ item.transactionId }}</dd>
        <dt>Envoyée le</dt>
        <dd>
          {{ item.declaredAt | date: 'd MMM y, HH:mm' }}
          @if (item.declarations > 1) {
            ({{ item.declarations }}e envoi, corrigé)
          }
        </dd>
        @if (item.hasProof) {
          <dt>Preuve</dt>
          <dd>
            @if (proof(); as image) {
              <button
                type="button"
                class="proof"
                aria-label="Agrandir la capture"
                (click)="enlarged.set(true)"
              >
                <img [src]="image" alt="Capture jointe par le candidat" />
                <span class="icon-button"><app-icon name="search" /></span>
              </button>
            } @else {
              {{ proofError() ?? 'Chargement…' }}
            }
          </dd>
        }
      </dl>
    </section>
    <section class="card" aria-labelledby="action-title">
      @if (item.status === 'A_VERIFIER') {
        <h2 id="action-title">Action de validation</h2>
        <p class="muted">
          Retrouvez d’abord cette transaction sur votre relevé {{ methods[item.method] }} : une
          capture se falsifie et ne prouve rien à elle seule.
        </p>
        @if (!item.buyerEmail) {
          <p class="alert warning">
            Ce compte a été supprimé : valider n’ouvrira aucun abonnement. Si l’argent est arrivé,
            il est à rembourser.
          </p>
        }
        <button type="button" class="button primary" (click)="confirming.set(true)">
          <app-icon name="check" />Valider et activer l’abonnement
        </button>
        <button
          type="button"
          class="button reject"
          [disabled]="pending()"
          (click)="refuse(reason.value)"
        >
          <app-icon name="x" />Rejeter la demande
        </button>
        <div class="field">
          <label for="deposit-reason">Motif (si rejet)</label>
          <textarea
            #reason
            id="deposit-reason"
            rows="3"
            maxlength="300"
            placeholder="Ex : Paiement non reçu…"
            aria-describedby="deposit-reason-hint"
          ></textarea>
          <p class="muted" id="deposit-reason-hint">
            Le candidat le lira et pourra corriger sa demande.
          </p>
        </div>
        @if (!confirming() && error(); as message) {
          <p class="alert" role="alert">{{ message }}</p>
        }
      } @else {
        <h2 id="action-title">Décision</h2>
        <p>
          <span [class]="'badge tone-' + views[item.status].tone">{{
            views[item.status].label
          }}</span>
          par {{ item.decidedBy }}, le {{ item.decidedAt | date: 'd MMM y, HH:mm' }}
        </p>
        @if (item.refusalReason; as text) {
          <p>Motif : {{ text }}</p>
        }
      }
    </section>
    @if (enlarged() && proof(); as image) {
      <app-modal heading="Capture jointe" (closed)="enlarged.set(false)">
        <div class="large"><img [src]="image" alt="Capture jointe par le candidat" /></div>
      </app-modal>
    }
    @if (confirming()) {
      <app-confirm-dialog
        heading="Activer cet abonnement ?"
        action="Oui, activer Premium"
        [pending]="pending()"
        [error]="error()"
        (confirmed)="validate()"
        (closed)="confirming.set(false)"
      >
        <p>
          Confirmez que la transaction <strong>{{ item.transactionId }}</strong>, de
          <strong>{{ item.amount | money }}</strong>, figure sur votre relevé
          {{ methods[item.method] }}. Cette décision est définitive.
        </p>
      </app-confirm-dialog>
    }
  `,
  styles: `
    :host,
    section {
      display: grid;
      gap: 1rem;
      align-content: start;
    }
    section {
      gap: 0.8rem;
      padding: 1rem;
    }
    h2 {
      display: flex;
      gap: 0.5rem;
      align-items: center;
      margin: 0;
      font-size: 1.15rem;
    }
    h2 app-icon {
      color: var(--primary);
    }
    p {
      margin: 0;
    }
    dl {
      display: grid;
      grid-template-columns: auto minmax(0, 1fr);
      gap: 0.45rem 1rem;
      margin: 0;
    }
    dt {
      color: var(--muted);
    }
    dd {
      margin: 0;
      font-weight: 600;
      overflow-wrap: anywhere;
    }
    img {
      display: block;
      max-width: 100%;
      border: 1px solid var(--line);
      border-radius: 8px;
    }
    .proof {
      display: flex;
      gap: 0.75rem;
      align-items: center;
      padding: 0;
      border: 0;
      background: none;
      cursor: zoom-in;
    }
    .proof img {
      max-height: 9rem;
    }
    .large {
      max-height: calc(100vh - 9rem);
      overflow-y: auto;
    }
    .button {
      justify-content: center;
    }
    .reject {
      color: var(--accent);
      background: none;
      border-color: var(--accent);
    }
  `,
})
export class DepositPanel implements OnInit {
  readonly deposit = input.required<Deposit>();
  /** Vrai si le dépôt est validé, faux s'il est rejeté. */
  readonly decided = output<boolean>();

  private readonly deposits = inject(Deposits);
  protected readonly methods = METHOD_LABELS;
  protected readonly views = DEPOSIT_VIEWS;
  protected readonly proof = signal<string | null>(null);
  protected readonly proofError = signal<string | null>(null);
  protected readonly enlarged = signal(false);
  protected readonly confirming = signal(false);
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);

  async ngOnInit(): Promise<void> {
    if (!this.deposit().hasProof) {
      return;
    }
    try {
      const image = await firstValueFrom(this.deposits.proof(this.deposit().id));
      // La politique de sécurité refuse les adresses blob:.
      const reader = new FileReader();
      reader.onload = () => this.proof.set(String(reader.result));
      reader.readAsDataURL(image);
    } catch (error) {
      this.proofError.set(`Capture illisible. ${toApiError(error).message}`);
    }
  }

  protected async validate(): Promise<void> {
    await this.decide(true, () => firstValueFrom(this.deposits.validate(this.deposit().id)));
  }

  protected async refuse(reason: string): Promise<void> {
    if (!reason.trim()) {
      this.error.set('Indiquez le motif du rejet.');
      return;
    }
    await this.decide(false, () =>
      firstValueFrom(this.deposits.refuse(this.deposit().id, reason.trim())),
    );
  }

  private async decide(validated: boolean, action: () => Promise<void>): Promise<void> {
    if (this.pending()) {
      return;
    }
    this.pending.set(true);
    this.error.set(null);
    try {
      await action();
      this.decided.emit(validated);
    } catch (error) {
      this.error.set(toApiError(error).message);
    } finally {
      this.pending.set(false);
    }
  }
}
