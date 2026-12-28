import { DatePipe } from '@angular/common';
import { Component, input, output, signal } from '@angular/core';
import { TemporaryPassword } from '../core/models';
import { Modal } from '../shared/modal';

/** Seul moment où le mot de passe provisoire est affiché. */
@Component({
  selector: 'app-temporary-password-dialog',
  imports: [DatePipe, Modal],
  template: `
    <app-modal heading="Mot de passe provisoire" (closed)="closed.emit()">
      <p>
        À transmettre vous-même à {{ issued().user.fullName }}, de vive voix ou par un moyen privé.
        <strong>Il ne sera plus affiché.</strong>
      </p>
      <dl>
        <dt>Adresse e-mail</dt>
        <dd>{{ issued().user.email }}</dd>
        <dt>Mot de passe provisoire</dt>
        <dd>
          <code>{{ issued().temporaryPassword }}</code>
        </dd>
      </dl>
      <p>
        La personne devra choisir le sien dès sa connexion, au plus tard le
        {{ issued().user.temporaryPasswordExpiresAt | date: "d MMMM 'à' HH:mm" }}.
      </p>
      <div class="buttons">
        <button type="button" class="button primary" (click)="copy()">
          Copier le mot de passe
        </button>
        <button type="button" class="button quiet" (click)="closed.emit()">J'ai terminé</button>
      </div>
      <p class="muted" role="status">{{ feedback() }}</p>
    </app-modal>
  `,
  styles: `
    p {
      margin: 0 0 1rem;
    }
    p[role='status'] {
      min-height: 1.5rem;
      margin: 0.5rem 0 0;
    }
    dl {
      margin: 0 0 1rem;
      padding: 0.9rem 1rem;
      background: var(--primary-soft);
      border-radius: var(--radius);
    }
    dt {
      font-size: 0.875rem;
    }
    dd {
      margin: 0;
      overflow-wrap: anywhere;
      font-weight: 600;
    }
    dd + dt {
      margin-top: 0.6rem;
    }
    code {
      font-size: 1.25rem;
      user-select: all;
    }
  `,
})
export class TemporaryPasswordDialog {
  readonly issued = input.required<TemporaryPassword>();
  readonly closed = output<void>();
  protected readonly feedback = signal('');

  protected async copy(): Promise<void> {
    try {
      await navigator.clipboard.writeText(this.issued().temporaryPassword);
      this.feedback.set('Mot de passe copié.');
    } catch {
      this.feedback.set('Copie impossible ici : sélectionnez le mot de passe et copiez-le.');
    }
  }
}
