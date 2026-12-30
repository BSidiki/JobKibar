import { DatePipe } from '@angular/common';
import { Component, OnInit, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { METHOD_LABELS } from '../commercial/labels';
import { toApiError } from '../core/api-error';
import { Deposits } from '../core/deposits';
import { Deposit } from '../core/models';
import { Modal } from '../shared/modal';
import { MoneyPipe } from '../shared/money';

/** Vérification d'un dépôt : ce qu'il faut retrouver sur le relevé, puis la décision. */
@Component({
  selector: 'app-deposit-dialog',
  imports: [DatePipe, Modal, MoneyPipe],
  template: `
    <app-modal heading="Vérifier ce dépôt" (closed)="closed.emit()">
      @let item = deposit();
      <div class="body">
        <p>
          Cherchez cette transaction sur votre relevé <strong>{{ methods[item.method] }}</strong>.
          Une capture d’écran se falsifie : elle ne prouve rien à elle seule.
        </p>
        <dl>
          <dt>Transaction</dt>
          <dd>{{ item.transactionId }}</dd>
          <dt>Montant</dt>
          <dd>{{ item.amount | money }}</dd>
          <dt>Envoyé par</dt>
          <dd>{{ item.senderPhone ?? 'Compte supprimé' }}</dd>
          <dt>Reçu sur</dt>
          <dd>{{ item.accountNumber }}</dd>
          <dt>Déclaré le</dt>
          <dd>{{ item.declaredAt | date: 'd MMM y, HH:mm' }}</dd>
          <dt>Référence</dt>
          <dd>{{ item.reference }}</dd>
        </dl>
        @if (item.declarations > 1) {
          <p class="hint">Déclaration corrigée après un refus ({{ item.declarations }}e envoi).</p>
        }
        @if (!item.buyerEmail) {
          <p class="alert warning">
            Ce compte a été supprimé : valider n’ouvrira aucun abonnement. Si l’argent est arrivé,
            il est à rembourser.
          </p>
        }
        @if (item.hasProof) {
          @if (proof(); as image) {
            <button
              type="button"
              class="proof"
              [class.large]="large()"
              [attr.aria-label]="large() ? 'Réduire la capture' : 'Agrandir la capture'"
              (click)="large.set(!large())"
            >
              <img [src]="image" alt="Capture jointe par le candidat" />
            </button>
          } @else {
            <p class="hint">Chargement de la capture…</p>
          }
        }
        @if (refusing()) {
          <div class="field">
            <label for="deposit-reason">Motif du refus</label>
            <textarea
              #reason
              id="deposit-reason"
              rows="3"
              maxlength="300"
              aria-describedby="deposit-reason-hint"
            ></textarea>
            <p class="hint" id="deposit-reason-hint">
              Le candidat le lira et pourra corriger sa déclaration. Exemple : « Transaction
              introuvable sur notre relevé. »
            </p>
          </div>
          @if (error(); as message) {
            <p class="alert" role="alert">{{ message }}</p>
          }
          <div class="buttons">
            <button
              type="button"
              class="button danger"
              [disabled]="pending()"
              (click)="refuse(reason.value)"
            >
              Refuser le dépôt
            </button>
            <button type="button" class="button quiet" (click)="refusing.set(false)">Retour</button>
          </div>
        } @else {
          <label class="check">
            <input #seen type="checkbox" (change)="verified.set(seen.checked)" />
            J’ai retrouvé cette transaction et ce montant exact sur le relevé.
          </label>
          @if (error(); as message) {
            <p class="alert" role="alert">{{ message }}</p>
          }
          <div class="buttons">
            <button
              type="button"
              class="button primary"
              [disabled]="pending() || !verified()"
              (click)="validate()"
            >
              Valider et ouvrir Premium
            </button>
            <button type="button" class="button danger" (click)="refusing.set(true)">
              Refuser…
            </button>
            <button type="button" class="button quiet" (click)="closed.emit()">Annuler</button>
          </div>
        }
      </div>
    </app-modal>
  `,
  styles: `
    .body {
      display: grid;
      gap: 0.9rem;
      max-height: calc(100vh - 8rem);
      overflow-y: auto;
    }
    p {
      margin: 0;
    }
    dl {
      display: grid;
      grid-template-columns: auto 1fr;
      gap: 0.4rem 1rem;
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
    .proof {
      justify-self: center;
      padding: 0;
      border: 0;
      background: none;
      cursor: zoom-in;
    }
    .proof.large {
      cursor: zoom-out;
    }
    .large img {
      max-height: none;
    }
    img {
      display: block;
      max-width: 100%;
      max-height: 11rem;
      border: 1px solid var(--line);
      border-radius: 8px;
    }
    .hint {
      color: var(--muted);
      font-size: 0.875rem;
    }
    .check {
      display: flex;
      gap: 0.6rem;
      align-items: flex-start;
    }
    .check input {
      flex: none;
      width: 1.25rem;
      height: 1.25rem;
      min-height: 0;
      margin: 0;
    }
  `,
})
export class DepositDialog implements OnInit {
  readonly deposit = input.required<Deposit>();
  /** Vrai si le dépôt est validé, faux s'il est refusé. */
  readonly decided = output<boolean>();
  readonly closed = output<void>();

  private readonly deposits = inject(Deposits);
  protected readonly methods = METHOD_LABELS;
  protected readonly proof = signal<string | null>(null);
  protected readonly large = signal(false);
  protected readonly verified = signal(false);
  protected readonly refusing = signal(false);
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
      this.error.set(`Capture illisible. ${toApiError(error).message}`);
    }
  }

  protected async validate(): Promise<void> {
    await this.decide(true, () => firstValueFrom(this.deposits.validate(this.deposit().id)));
  }

  protected async refuse(reason: string): Promise<void> {
    if (!reason.trim()) {
      this.error.set('Indiquez le motif du refus.');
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
